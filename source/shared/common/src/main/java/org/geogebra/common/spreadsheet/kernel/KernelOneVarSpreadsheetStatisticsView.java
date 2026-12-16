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

package org.geogebra.common.spreadsheet.kernel;

import java.util.List;

import org.geogebra.common.gui.view.table.dialog.StatisticGroup;
import org.geogebra.common.gui.view.table.dialog.StatisticGroupsBuilder;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoList;
import org.geogebra.common.kernel.statistics.AlgoCellRange;
import org.geogebra.common.spreadsheet.core.SpreadsheetReference;
import org.geogebra.common.spreadsheet.core.SpreadsheetStatistics;
import org.geogebra.common.spreadsheet.core.SpreadsheetStatistics.DataRange;
import org.geogebra.common.spreadsheet.core.SpreadsheetStatistics.Input.OneVarInput;
import org.geogebra.common.spreadsheet.core.SpreadsheetStatistics.OneVarInputType;
import org.geogebra.common.spreadsheet.core.SpreadsheetStatistics.Result;
import org.geogebra.common.spreadsheet.core.SpreadsheetStatistics.StatisticsReferenceDelegate;
import org.geogebra.common.spreadsheet.core.SpreadsheetStatisticsView;
import org.geogebra.common.spreadsheet.core.TabularRange;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public final class KernelOneVarSpreadsheetStatisticsView
		extends KernelSpreadsheetStatisticsView<OneVarInput>
		implements SpreadsheetStatisticsView.OneVar {

	private @Nullable AlgoCellRange algoCellRange;
	private @Nullable AlgoCellRange frequencyCellRange;
	private @Nullable OneVarInputType calculatedInputType;

	KernelOneVarSpreadsheetStatisticsView(
			@NonNull Kernel kernel,
			@NonNull StatisticGroupsBuilder statisticGroupsBuilder,
			@NonNull TabularRange range,
			@NonNull StatisticsReferenceDelegate statisticsReferenceDelegate) {
		super(
				kernel,
				statisticGroupsBuilder,
				defaultInput(range),
				"1VariableStatistics",
				statisticsReferenceDelegate);
		recalculate();
	}

	// -- KernelSpreadsheetStatisticsView --

	@Override
	protected @NonNull Result calculate(@NonNull OneVarInput input) {
		// After the user changes the input type, focus the first range that needs input.
		boolean focusInvalidRange = input.inputType() != calculatedInputType;
		calculatedInputType = input.inputType();
		SpreadsheetReference inputRange = input.cellRange();
		if (inputRange == null || inputRange.isSingleCell()) {
			return invalidRangeResult(input.inputType(), DataRange.X, focusInvalidRange);
		}
		algoCellRange = setCellRange(inputRange, algoCellRange);
		algoCellRange.compute();
		GeoList list = algoCellRange.getList();
		if (input.inputType() == OneVarInputType.DATA_AND_FREQUENCIES) {
			return calculateWithFrequencies(inputRange, list, input.frequencyRange(), focusInvalidRange);
		}

		GeoList cleanedList = statisticGroupsBuilder.getCleanListOneVariable(list);
		if (cleanedList.isEmptyList()) {
			return newInvalidResult(SpreadsheetStatistics.Error.NUMERIC_DATA_RANGE_REQUIRED, null);
		}
		List<StatisticGroup> statistics =
				statisticGroupsBuilder.buildOneVariableStatistics(cleanedList, "x");
		if (statistics.isEmpty()) {
			return newInvalidResult(SpreadsheetStatistics.Error.NUMERIC_DATA_RANGE_REQUIRED, null);
		}
		return new Result.GroupList(statistics);
	}

	private @NonNull Result calculateWithFrequencies(
			@NonNull SpreadsheetReference valueRange,
			@NonNull GeoList values,
			@Nullable SpreadsheetReference frequencyRange,
			boolean focusInvalidRange) {
		if (frequencyRange == null
				|| frequencyRange.isSingleCell()
				|| frequencyRange.cellCount() != valueRange.cellCount()) {
			return invalidRangeResult(
					OneVarInputType.DATA_AND_FREQUENCIES, DataRange.Y, focusInvalidRange);
		}
		frequencyCellRange = setCellRange(frequencyRange, frequencyCellRange);
		frequencyCellRange.compute();
		GeoList frequencies = frequencyCellRange.getList();
		// empty cells are not in the lists, so values and frequencies would not match
		if (values.size() != frequencies.size()) {
			return newInvalidResult(
					SpreadsheetStatistics.Error.TWO_NUMERIC_DATA_RANGES_OF_EQUAL_LENGTH_REQUIRED, null);
		}
		GeoList[] cleanedLists = statisticGroupsBuilder.getCleanListsTwoVariable(values, frequencies);
		List<StatisticGroup> statistics =
				statisticGroupsBuilder.buildOneVariableStatistics(cleanedLists[0], cleanedLists[1], "x");
		if (statistics.isEmpty()) {
			return newInvalidResult(
					SpreadsheetStatistics.Error.TWO_NUMERIC_DATA_RANGES_OF_EQUAL_LENGTH_REQUIRED, null);
		}
		return new Result.GroupList(statistics);
	}

	private @NonNull Result invalidRangeResult(
			@NonNull OneVarInputType inputType, @NonNull DataRange dataRange, boolean focusInvalidRange) {
		SpreadsheetStatistics.Error error = inputType == OneVarInputType.RAW_DATA
				? SpreadsheetStatistics.Error.NUMERIC_DATA_RANGE_REQUIRED
				: SpreadsheetStatistics.Error.TWO_NUMERIC_DATA_RANGES_OF_EQUAL_LENGTH_REQUIRED;
		return focusInvalidRange
				? new Result.Invalid(error, dataRange)
				: newInvalidResult(error, dataRange);
	}

	@Override
	protected boolean isWithinAlgoRange(@NonNull GeoElement element) {
		SpreadsheetReference cellRange = getInput().cellRange();
		SpreadsheetReference frequencyRange = getInput().frequencyRange();
		return cellRange != null && isElementInRange(element, cellRange)
				|| getInput().inputType() == OneVarInputType.DATA_AND_FREQUENCIES
						&& frequencyRange != null
						&& isElementInRange(element, frequencyRange);
	}

	@Override
	public void updateInputRange(@NonNull SpreadsheetReference reference, DataRange range) {
		OneVarInput input = getInput();
		setInput(
				range == DataRange.X
						? new OneVarInput(input.inputType(), reference, input.frequencyRange())
						: new OneVarInput(input.inputType(), input.cellRange(), reference));
	}

	// -- SpreadsheetStatisticsView.OneVar --

	@Override
	public void setInputType(@NonNull OneVarInputType inputType) {
		OneVarInput input = getInput();
		if (inputType == input.inputType()) {
			return;
		}
		setInput(
				inputType == OneVarInputType.RAW_DATA
						? new OneVarInput(mergedDataAndFrequencies(input))
						: splitRawData(input.cellRange()));
		commitInput();
	}

	@Override
	public void tearDown() {
		super.tearDown();
		removeCellRanges();
	}

	// -- View

	@Override
	public void reset() {
		super.reset();
		removeCellRanges();
	}

	@Override
	public int getViewID() {
		return 727;
	}

	private static @NonNull OneVarInput defaultInput(@NonNull TabularRange range) {
		return range.getWidth() == 2
				? dataAndFrequencies(range)
				: new OneVarInput(SpreadsheetReference.fromRange(range));
	}

	private static @NonNull OneVarInput splitRawData(@Nullable SpreadsheetReference rawData) {
		if (rawData != null && rawData.toTabularRange().getWidth() == 2) {
			return dataAndFrequencies(rawData.toTabularRange());
		}
		return new OneVarInput(OneVarInputType.DATA_AND_FREQUENCIES, rawData, null);
	}

	private static @NonNull OneVarInput dataAndFrequencies(@NonNull TabularRange range) {
		return new OneVarInput(
				OneVarInputType.DATA_AND_FREQUENCIES,
				SpreadsheetReference.fromRange(range.firstColumn()),
				SpreadsheetReference.fromRange(range.secondColumn()));
	}

	private static @Nullable SpreadsheetReference mergedDataAndFrequencies(
			@NonNull OneVarInput input) {
		SpreadsheetReference cellRange = input.cellRange();
		SpreadsheetReference frequencyRange = input.frequencyRange();
		if (cellRange == null || frequencyRange == null) {
			return cellRange;
		}
		TabularRange data = cellRange.toTabularRange();
		TabularRange frequencies = frequencyRange.toTabularRange();
		boolean adjacentColumns = data.getWidth() == 1
				&& frequencies.getWidth() == 1
				&& frequencies.getMinColumn() == data.getMinColumn() + 1
				&& frequencies.getMinRow() == data.getMinRow()
				&& frequencies.getMaxRow() == data.getMaxRow();
		return adjacentColumns
				? SpreadsheetReference.fromRange(new TabularRange(
						data.getMinRow(), data.getMinColumn(), data.getMaxRow(), frequencies.getMinColumn()))
				: cellRange;
	}

	private void removeCellRanges() {
		if (algoCellRange != null) {
			algoCellRange.remove();
			algoCellRange = null;
		}
		if (frequencyCellRange != null) {
			frequencyCellRange.remove();
			frequencyCellRange = null;
		}
	}
}
