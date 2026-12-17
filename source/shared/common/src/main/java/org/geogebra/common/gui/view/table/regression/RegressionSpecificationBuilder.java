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

package org.geogebra.common.gui.view.table.regression;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.geogebra.common.kernel.statistics.Regression;

public class RegressionSpecificationBuilder {

	private final ArrayList<RegressionSpecification> specs = new ArrayList<>();

	/**
	 * @param listSize size of the selected list
	 * @return all available regression types
	 */
	public List<RegressionSpecification> getForListSize(int listSize) {
		if (specs.isEmpty()) {
			addStandardSpecs();
		}
		return specs.stream()
				.filter(spec -> spec.getCoeffOrdering().length() <= listSize)
				.collect(Collectors.toList());
	}

	private void addStandardSpecs() {
		addSpec(Regression.LINEAR, 1, null, "ba");
		addSpec(Regression.LOG, 0, "y = a + b\\cdot \\ln(x)", "ab");
		addSpec(Regression.POW, 0, "y = a \\cdot x^b", "ab");
		addSpec(Regression.POLY, 2, null, "cba");
		addSpec(Regression.POLY, 3, null, "dcba");
		addSpec(Regression.POLY, 4, null, "edcba");
		addSpec(Regression.EXP, 0, "y = a \\cdot e^{b\\ x}", "ab");
		addSpec(Regression.GROWTH, 0, "y = a \\cdot b^x", "ab");
		addSpec(Regression.SIN, 0, "y = a \\cdot \\sin(b\\ x + c) + d", "dabc");
		addSpec(Regression.LOGISTIC, 0, "y = \\frac{a}{1 + b\\cdot e^{-c\\ x}}", "bca");
	}

	private void addSpec(
			Regression regression, int polynomialDegree, String formula, String coefficientOrdering) {
		specs.add(new StandardRegressionSpecification(
				regression, polynomialDegree, formula, coefficientOrdering));
	}
}
