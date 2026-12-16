/*
 * GeoGebra - Dynamic Mathematics for Everyone
 * Copyright (c) GeoGebra GmbH, Altenbergerstr. 69, 4040 Linz, Austria
 * https://www.geogebra.org
 *
 * This file is licensed by GeoGebra GmbH under the EUPL 1.2 licence and
 * may be used under the EUPL 1.2 in compatible projects (see Article 5
 * and the Appendix of EUPL 1.2 for details).
 * You may obtain a copy of the licence at:
 * https://interoperable-europe.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Note: The overall GeoGebra software package is free to use for
 * non-commercial purposes only.
 * See https://www.geogebra.org/license for full licensing details
 */

package org.geogebra.common.gui.view.table.dialog;

import static org.geogebra.common.kernel.statistics.Statistic.COVARIANCE;
import static org.geogebra.common.kernel.statistics.Statistic.LENGTH;
import static org.geogebra.common.kernel.statistics.Statistic.MAX;
import static org.geogebra.common.kernel.statistics.Statistic.MEAN;
import static org.geogebra.common.kernel.statistics.Statistic.MEDIAN;
import static org.geogebra.common.kernel.statistics.Statistic.MIN;
import static org.geogebra.common.kernel.statistics.Statistic.PMCC;
import static org.geogebra.common.kernel.statistics.Statistic.Q1;
import static org.geogebra.common.kernel.statistics.Statistic.Q3;
import static org.geogebra.common.kernel.statistics.Statistic.SAMPLE_SD;
import static org.geogebra.common.kernel.statistics.Statistic.SD;
import static org.geogebra.common.kernel.statistics.Statistic.SIGMAXX;
import static org.geogebra.common.kernel.statistics.Statistic.SIGMAXY;
import static org.geogebra.common.kernel.statistics.Statistic.SUM;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.geogebra.common.gui.view.table.TableUtil;
import org.geogebra.common.kernel.CircularDefinitionException;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.arithmetic.Command;
import org.geogebra.common.kernel.arithmetic.ExpressionNode;
import org.geogebra.common.kernel.arithmetic.MyVecNode;
import org.geogebra.common.kernel.commands.AlgebraProcessor;
import org.geogebra.common.kernel.commands.CommandNotFoundError;
import org.geogebra.common.kernel.commands.CommandNotLoadedError;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoList;
import org.geogebra.common.kernel.kernelND.GeoElementND;
import org.geogebra.common.kernel.kernelND.GeoEvaluatable;
import org.geogebra.common.kernel.statistics.Statistic;
import org.geogebra.common.plugin.Operation;
import org.geogebra.common.util.debug.Log;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Builds {@link StatisticGroup}s to be displayed by client implementations.
 */
public class StatisticGroupsBuilder {

	private static final List<Statistic> ONE_VAR_STATISTICS =
			Arrays.asList(MEAN, SUM, SIGMAXX, SAMPLE_SD, SD);
	private static final List<Statistic> FIVE_NUMBER_SUMMARY =
			Arrays.asList(MIN, Q1, MEDIAN, Q3, MAX);
	private static final List<Statistic> MIN_MAX = Arrays.asList(MIN, MAX);
	private static final List<Statistic> TWO_VAR_STATISTICS =
			Arrays.asList(SIGMAXY, PMCC, COVARIANCE);

	private @Nullable StatisticsFilter statisticsFilter = null;

	/**
	 * Sets a filter to restrict certain statistics from being built.
	 * @param statisticsFilter a statistics filter to be set
	 */
	public void setStatisticsFilter(@Nullable StatisticsFilter statisticsFilter) {
		this.statisticsFilter = statisticsFilter;
	}

	/**
	 * @param variable variable list to build statistics on
	 * @param variableName name of the variable
	 * @return one variable statistics
	 */
	public List<StatisticGroup> buildOneVariableStatistics(
			GeoEvaluatable variable, String variableName) {
		GeoList cleanVariable = removeUndefinedValues(variable);
		List<StatisticGroup.Row> rows = new ArrayList<>();
		// use command strings, not algos, to make sure code splitting works in Web
		addRows(rows, ONE_VAR_STATISTICS, variableName, cleanVariable);
		addRows(rows, List.of(LENGTH), variableName, cleanVariable);
		addRows(rows, FIVE_NUMBER_SUMMARY, variableName, cleanVariable);
		return rows.isEmpty() ? List.of() : List.of(new StatisticGroup(null, rows));
	}

	/**
	 * Builds one variable statistics from data values and their frequencies.
	 * @param values data values without undefined or non-numeric elements
	 * @param frequencies frequencies of the data values, with the same length as {@code values}
	 * @param variableName name of the variable
	 * @return one variable statistics, in the same order as for raw data
	 */
	public List<StatisticGroup> buildOneVariableStatistics(
			GeoList values, GeoList frequencies, String variableName) {
		if (values.size() < 2) {
			return List.of();
		}
		List<StatisticGroup.Row> rows = new ArrayList<>();
		addRows(rows, ONE_VAR_STATISTICS, variableName, values, frequencies);
		// like in Classic, the number of observations is the sum of the frequencies
		addRow(rows, LENGTH, Commands.Sum.name(), variableName, frequencies);
		addRows(rows, FIVE_NUMBER_SUMMARY, variableName, values, frequencies);
		return rows.isEmpty() ? List.of() : List.of(new StatisticGroup(null, rows));
	}

	private GeoList removeUndefinedValues(GeoEvaluatable list) {
		GeoList cleanList = new GeoList(list.getKernel().getConstruction());
		if (list instanceof GeoList && ((GeoList) list).size() >= 2) {
			((GeoList) list).elements().filter(GeoElement::isDefined).forEach(cleanList::add);
		}
		return cleanList;
	}

	/**
	 * @param variable1 first variable
	 * @param variableName1 name of the first variable
	 * @param variable2 second variable
	 * @param variableName2 name of the second variable
	 * @return two variable statistic groups
	 */
	public List<StatisticGroup> buildTwoVariableStatistics(
			GeoEvaluatable variable1,
			String variableName1,
			GeoEvaluatable variable2,
			String variableName2) {
		List<StatisticGroup> statisticGroups = new ArrayList<>();
		GeoList[] cleanLists = getCleanListsTwoVariable(variable1, variable2);
		Kernel kernel = cleanLists[0].getKernel();

		List<StatisticGroup.Row> xyRows = new ArrayList<>();
		addRows(xyRows, TWO_VAR_STATISTICS, variableName1 + variableName2, cleanLists);
		addRows(xyRows, List.of(LENGTH), variableName1, cleanLists[0]);
		if (!xyRows.isEmpty()) {
			statisticGroups.add(new StatisticGroup(
					TableUtil.getStatisticsHeading(
							variableName1 + " " + variableName2, kernel.getLocalization()),
					xyRows));
		}

		List<StatisticGroup.Row> xRows = new ArrayList<>();
		addRows(xRows, ONE_VAR_STATISTICS, variableName1, cleanLists[0]);
		addRows(xRows, MIN_MAX, variableName1, cleanLists[0]);
		if (!xRows.isEmpty()) {
			statisticGroups.add(new StatisticGroup(
					TableUtil.getStatisticsHeading(variableName1, kernel.getLocalization()), xRows));
		}

		List<StatisticGroup.Row> yRows = new ArrayList<>();
		addRows(yRows, ONE_VAR_STATISTICS, variableName2, cleanLists[1]);
		addRows(yRows, MIN_MAX, variableName2, cleanLists[1]);
		if (!yRows.isEmpty()) {
			statisticGroups.add(new StatisticGroup(
					TableUtil.getStatisticsHeading(variableName2, kernel.getLocalization()), yRows));
		}

		return statisticGroups;
	}

	/**
	 * Strip undefined or non-numeric elements from a list.
	 * @param variable A list of elements
	 * @return A new list where all undefined or non-numeric elements have been dropped.
	 */
	public @NonNull GeoList getCleanListOneVariable(GeoEvaluatable variable) {
		// `getCleanListsTwoVariable` wraps variables in a MyVecNode, so if the variable contains
		// non-numeric values, they become undefined. To replace this call, we need to implement
		// removing non-numeric values from a list as an Algo.
		// See https://git.geogebra.org/ggb/geogebra/-/merge_requests/10570#note_100105
		return getCleanListsTwoVariable(variable, variable)[0];
	}

	/**
	 * Strip undefined or non-numeric element pairs from a pair of variables, keeping only items
	 * where both variables have a number at a given index.
	 * @param variable1 first variable
	 * @param variable2 second variable
	 * @return A new pair of lists where all pairs of undefined or non-numeric elements have been
	 * dropped.
	 */
	public @NonNull GeoList[] getCleanListsTwoVariable(
			GeoEvaluatable variable1, GeoEvaluatable variable2) {
		Kernel kernel = variable1.getKernel();
		Command cleanData = new Command(kernel, Commands.RemoveUndefined.getCommand(), false);
		MyVecNode points = new MyVecNode(kernel, variable1, variable2);
		cleanData.addArgument(points.wrap());
		ExpressionNode xCoordExpr =
				new ExpressionNode(kernel, cleanData.wrap(), Operation.XCOORD, null);
		ExpressionNode yCoordExpr =
				new ExpressionNode(kernel, cleanData.wrap(), Operation.YCOORD, null);
		AlgebraProcessor algebraProcessor = kernel.getAlgebraProcessor();

		try {
			GeoElementND resultX = algebraProcessor.processValidExpressionSilent(xCoordExpr)[0];
			GeoElementND resultY = algebraProcessor.processValidExpressionSilent(yCoordExpr)[0];
			// use command strings, not algos, to make sure code splitting works in Web
			return new GeoList[] {(GeoList) resultX, (GeoList) resultY};
		} catch (RuntimeException | CircularDefinitionException e) {
			return new GeoList[] {
				new GeoList(kernel.getConstruction()), new GeoList(kernel.getConstruction())
			};
		}
	}

	private void addRows(
			List<StatisticGroup.Row> rows,
			List<Statistic> statistics,
			String variableName,
			GeoList... variables) {
		if (variables.length == 0 || variables[0].size() < 2) {
			return;
		}
		for (Statistic statistic : statistics) {
			addRow(rows, statistic, statistic.getCommandName(), variableName, variables);
		}
	}

	private void addRow(
			List<StatisticGroup.Row> rows,
			Statistic statistic,
			String commandName,
			String variableName,
			GeoList... arguments) {
		if (statisticsFilter != null && !statisticsFilter.isAllowed(statistic)) {
			return;
		}
		Kernel kernel = arguments[0].getKernel();
		Command command = new Command(kernel, commandName, false);
		for (GeoElementND list : arguments) {
			command.addArgument(list.wrap());
		}

		try {
			AlgebraProcessor algebraProcessor = kernel.getAlgebraProcessor();
			GeoElementND result = algebraProcessor.processValidExpressionSilent(command)[0];
			String label = kernel.getLocalization().getMenu(statistic.getMenuLocalizationKey());
			String value = result.toValueString(StringTemplate.defaultTemplate);
			String clipboardValue = result.toValueString(StringTemplate.maxDecimals);
			String lhs = statistic.getLHS(kernel.getLocalization(), variableName);
			rows.add(new StatisticGroup.Row(label, lhs + " = " + value, true, clipboardValue));
		} catch (CommandNotLoadedError err) {
			throw err;
		} catch (CommandNotFoundError err) {
			Log.debug(err.getMessage());
		} catch (Throwable e) {
			Log.debug(e);
		}
	}
}
