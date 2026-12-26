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
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.algos.AlgoElement;
import org.geogebra.common.kernel.arithmetic.ArbitraryConstantRegistry;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoNumberValue;
import org.geogebra.common.kernel.geos.GeoNumeric;
import org.geogebra.common.util.MyMath;

/**
 * Algorithm for NextPrime and PreviousPrime
 */
public class AlgoNextPreviousPrime extends AlgoElement implements UsesCAS {

	private final GeoNumberValue init;
	private final GeoNumeric result;
	private final boolean next;
	private final ArbitraryConstantRegistry arbconst = new ArbitraryConstantRegistry(this);

	/**
	 * @param cons
	 *            construction
	 * @param label
	 *            label for output
	 * @param init
	 *            where to start seeking from primes
	 * @param next
	 *            true for NextPrime, false for PreviousPrime
	 */
	public AlgoNextPreviousPrime(Construction cons, String label, GeoNumberValue init, boolean next) {
		super(cons);
		this.init = init;
		this.next = next;
		result = new GeoNumeric(cons);
		setInputOutput();
		compute();
		result.setLabel(label);
	}

	@Override
	protected void setInputOutput() {
		setOnlyOutput(result);
		input = new GeoElement[] {init.toGeoElement()};
		setDependencies();
	}

	@Override
	public void compute() {
		if (!init.isDefined() || init.getDouble() > MyMath.LARGEST_INTEGER) {
			result.setUndefined();
			return;
		}
		StringBuilder sb = new StringBuilder(30);
		sb.append(next ? "NextPrime(" : "PreviousPrime(");
		sb.append(init.toValueString(StringTemplate.maxPrecision));
		sb.append(")");
		try {
			String functionOut = kernel.evaluateCachedGeoGebraCAS(sb.toString(), arbconst);
			if (functionOut == null || functionOut.length() == 0) {
				result.setUndefined();
			} else {
				// read result back into function
				result.setValue(Double.parseDouble(functionOut));
			}
		} catch (Throwable e) {
			result.setUndefined();
		}
	}

	@Override
	public Commands getClassName() {
		return next ? Commands.NextPrime : Commands.PreviousPrime;
	}

	/**
	 * @return resulting prime
	 */
	public GeoNumeric getResult() {
		return result;
	}

	// Locus equability makes no sense here

}
