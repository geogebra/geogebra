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
public class AlgoZProportionTest extends AlgoElement {
	// input
	private final GeoNumeric hypProportion;
	private final GeoNumeric proportion;
	private final GeoNumeric n;
	private final GeoText tail;

	private final GeoList result; // output
	private double se;

	/**
	 * @param cons
	 *            construction
	 * @param proportion
	 *            sample proportion
	 * @param n
	 *            sample size
	 * @param hypProportion
	 *            hypothesised proportion
	 * @param tail
	 *            &lt; &gt; for one-sided test, default two-sided
	 */
	public AlgoZProportionTest(
			Construction cons,
			GeoNumeric proportion,
			GeoNumeric n,
			GeoNumeric hypProportion,
			GeoText tail) {
		super(cons);
		this.hypProportion = hypProportion;
		this.tail = tail;
		this.proportion = proportion;
		this.n = n;
		result = new GeoList(cons);
		setInputOutput(); // for AlgoElement

		compute();
	}

	@Override
	public Commands getClassName() {
		return Commands.ZProportionTest;
	}

	@Override
	protected void setInputOutput() {

		input = new GeoElement[4];
		input[0] = proportion;
		input[1] = n;
		input[2] = hypProportion;
		input[3] = tail;

		setOnlyOutput(result);
		setDependencies(); // done by AlgoElement
	}

	/**
	 * @return {P value, Z test statistic}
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

		double n1 = n.getDouble();
		double hyp = hypProportion.getDouble();
		double phat = proportion.getDouble();

		se = Math.sqrt(hyp * (1 - hyp) / n1);
		double testStatistic = (phat - hyp) / se;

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
