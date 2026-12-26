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

package org.geogebra.common.kernel.cas;

import org.geogebra.common.kernel.Construction;
import org.geogebra.common.kernel.algos.AlgoElement;
import org.geogebra.common.kernel.arithmetic.ArbitraryConstantRegistry;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoFunction;
import org.geogebra.common.kernel.geos.GeoList;
import org.geogebra.common.kernel.geos.GeoNumeric;

/**
 * Try to expand the given function
 *
 * @author Michael Borcherds
 */
public class AlgoFactors extends AlgoElement implements UsesCAS {

	private final GeoFunction f; // input
	private final GeoList g; // output

	private final StringBuilder sb = new StringBuilder();
	private final ArbitraryConstantRegistry arbconst = new ArbitraryConstantRegistry(this);

	/**
	 * @param cons
	 *            construction
	 * @param label
	 *            label for output
	 * @param f
	 *            function
	 */
	public AlgoFactors(Construction cons, String label, GeoFunction f) {
		super(cons);
		this.f = f;

		g = new GeoList(cons);
		setInputOutput(); // for AlgoElement
		compute();
		g.setLabel(label);
	}

	@Override
	public Commands getClassName() {
		return Commands.Factors;
	}

	// for AlgoElement
	@Override
	protected void setInputOutput() {
		input = new GeoElement[1];
		input[0] = f;

		setOnlyOutput(g);
		setDependencies(); // done by AlgoElement
	}

	/**
	 * @return list of factors
	 */
	public GeoList getResult() {
		return g;
	}

	@Override
	public final void compute() {
		if (!f.isDefined()) {
			g.setUndefined();
			return;
		}

		try {
			// get function and function variable string using temp variable
			// prefixes,
			// e.g. f(x) = a x^2 returns {"ggbtmpvara ggbtmpvarx^2",
			// "ggbtmpvarx"}
			String[] funVarStr = f.getTempVarCASString(false);

			sb.setLength(0);
			sb.append("Numeric(Factors(");
			sb.append(funVarStr[0]); // function expression
			sb.append("))");
			// cached evaluation of MPReduce as we are only using variable
			// values
			String listOut = kernel.evaluateCachedGeoGebraCAS(sb.toString(), arbconst);

			if (listOut == null || listOut.length() == 0) {
				g.setUndefined();
			} else if ("?".equals(listOut)) {
				g.clear();
				GeoList factor = new GeoList(cons);
				factor.add(f.copy());
				factor.add(new GeoNumeric(cons, 1));
				g.setUndefined();
				g.add(factor);
			} else {
				// read result back into list
				g.set(kernel.getAlgebraProcessor().evaluateToList(listOut));

				// force first element in each row to be a function, even if
				// constant
				for (int i = 0; i < g.size() && g.get(i) instanceof GeoList; i++) {
					GeoList factor = (GeoList) g.get(i);
					if (factor.get(0) instanceof GeoNumeric) {
						GeoElement constant = factor.get(0);
						GeoElement exponent = factor.get(1);
						factor.remove(1);
						factor.remove(0);
						GeoFunction fn = new GeoFunction(cons);
						fn.set(constant);
						factor.add(fn);
						factor.add(exponent);
					}
				}
			}
		} catch (Throwable th) {
			g.setUndefined();
		}
	}
}
