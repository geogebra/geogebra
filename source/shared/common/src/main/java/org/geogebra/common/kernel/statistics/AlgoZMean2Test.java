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

package org.geogebra.common.kernel.statistics;

import org.apache.commons.math3.distribution.NormalDistribution;
import org.geogebra.common.kernel.Construction;
import org.geogebra.common.kernel.algos.AlgoElement;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoList;
import org.geogebra.common.kernel.geos.GeoNumeric;
import org.geogebra.common.kernel.geos.GeoText;
import org.geogebra.common.util.StringUtil;

/**
 *
 *
 * @author G. Sturr
 */
public class AlgoZMean2Test extends AlgoElement {
	// input
	private GeoNumeric mean;
	private final GeoNumeric sd;
	private GeoNumeric n;
	private GeoNumeric mean_2;
	private final GeoNumeric sd_2;
	private GeoNumeric n_2;
	private final GeoText tail;
	private GeoList list;
	private GeoList list2;

	private final GeoList result; // output
	private double se;

	/**
	 * @param cons
	 *            construction
	 * @param mean
	 *            first sample mean
	 * @param sd
	 *            first sample standard deviation
	 * @param n
	 *            first sample size
	 * @param mean_2
	 *            second sample mean
	 * @param sd_2
	 *            second sample standard deviation
	 * @param n_2
	 *            second sample size
	 * @param tail
	 *            &lt;, &gt; for one-sided test, anything else for two-sided
	 */
	public AlgoZMean2Test(
			Construction cons,
			GeoNumeric mean,
			GeoNumeric sd,
			GeoNumeric n,
			GeoNumeric mean_2,
			GeoNumeric sd_2,
			GeoNumeric n_2,
			GeoText tail) {
		super(cons);
		this.mean = mean;
		this.sd = sd;
		this.n = n;
		this.mean_2 = mean_2;
		this.sd_2 = sd_2;
		this.n_2 = n_2;
		this.tail = tail;
		result = new GeoList(cons);
		setInputOutput(); // for AlgoElement

		compute();
	}

	/**
	 * @param cons
	 *            construction
	 * @param label
	 *            output label
	 * @param list
	 *            first sample
	 * @param list2
	 *            second sample
	 * @param sd
	 *            standard deviation
	 * @param sd_2
	 *            second standard deviation
	 * @param tail
	 *            &lt;, &gt; for one-sided test, anything else for two-sided
	 *
	 */
	public AlgoZMean2Test(
			Construction cons,
			String label,
			GeoList list,
			GeoNumeric sd,
			GeoList list2,
			GeoNumeric sd_2,
			GeoText tail) {
		super(cons);

		this.list = list;
		this.sd = sd;
		this.list2 = list2;
		this.sd_2 = sd_2;
		this.tail = tail;
		result = new GeoList(cons);
		setInputOutput(); // for AlgoElement

		compute();
		result.setLabel(label);
	}

	@Override
	public Commands getClassName() {
		return Commands.ZMean2Test;
	}

	@Override
	protected void setInputOutput() {

		if (list == null) {
			input = new GeoElement[7];
			input[0] = mean;
			input[1] = sd;
			input[2] = n;
			input[3] = mean_2;
			input[4] = sd_2;
			input[5] = n_2;
			input[6] = tail;
		} else {
			input = new GeoElement[5];
			input[0] = list;
			input[1] = sd;
			input[2] = list2;
			input[3] = sd_2;
			input[4] = tail;
		}

		setOnlyOutput(result);
		setDependencies(); // done by AlgoElement
	}

	/**
	 * @return {lower confidence limit, upper confidence limit}.
	 */
	public GeoList getResult() {
		return result;
	}

	/**
	 * @return standard error
	 */
	public double getSE() {
		return se;
	}

	@Override
	public final void compute() {
		if (!StringUtil.isInequality(tail.getTextString())) {
			result.setUndefined();
			return;
		}

		double mean1, mean2;
		double n1, n2;

		double sd1 = sd.getDouble();
		double sd2 = sd_2.getDouble();

		if (list == null) {
			mean1 = mean.getDouble();
			mean2 = mean_2.getDouble();
			n1 = n.getDouble();
			n2 = n_2.getDouble();
		} else {
			mean1 = list.mean();
			n1 = list.size();
			mean2 = list2.mean();
			n2 = list2.size();
		}

		se = Math.sqrt(sd1 * sd1 / n1 + sd2 * sd2 / n2);
		double testStatistic = (mean1 - mean2) / se;

		NormalDistribution normalDist = new NormalDistribution(0, 1);
		double P;
		try {
			P = normalDist.cumulativeProbability(testStatistic);
		} catch (Exception e) {
			result.setUndefined();
			return;
		}

		P = AlgoZMeanTest.adjustPValue(P, testStatistic, tail);

		// put these results into the output list
		result.clear();
		result.addNumber(P, null);
		result.addNumber(testStatistic, null);
	}
}
