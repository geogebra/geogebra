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

import org.apache.commons.math3.analysis.UnivariateFunction;
import org.geogebra.common.kernel.Construction;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.commands.EvalInfo;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoNumeric;
import org.geogebra.common.kernel.geos.LengthCurve;
import org.geogebra.common.kernel.kernelND.GeoCurveCartesianND;

/**
 * @author Victor Franco Espino
 * @version 19-04-2007
 *
 *          Calculate Curve Length between the parameters t0 and t1: integral
 *          from t0 to t1 on T = sqrt(a'(t)^2+b'(t)^2)
 */
public class AlgoLengthCurve extends AlgoUsingTempCASalgo {

	private final GeoNumeric t0; // input
	private final GeoNumeric t1; // input
	private final GeoCurveCartesianND c; // c1 is c'(x)

	private final GeoNumeric length; // output
	private UnivariateFunction lengthCurve; // is T = sqrt(a'(t)^2+b'(t)^2)

	/**
	 * @param cons
	 *            construction
	 * @param label
	 *            label for output
	 * @param c
	 *            curve
	 * @param t0
	 *            start parameter
	 * @param t1
	 *            end parameter
	 */
	public AlgoLengthCurve(
			Construction cons, String label, GeoCurveCartesianND c, GeoNumeric t0, GeoNumeric t1) {
		super(cons);
		this.t0 = t0;
		this.t1 = t1;
		this.c = c;
		length = new GeoNumeric(cons);

		refreshCASResults();

		setInputOutput();
		compute();
		length.setLabel(label);
	}

	@Override
	public Commands getClassName() {
		return Commands.Length;
	}

	@Override
	protected void setInputOutput() {
		input = new GeoElement[3];
		input[0] = c;
		input[1] = t0;
		input[2] = t1;

		setOnlyOutput(length);
		setDependencies(); // done by AlgoElement
	}

	/**
	 * @return resulting length
	 */
	public GeoNumeric getLength() {
		return length;
	}

	@Override
	public final void compute() {
		double a = t0.getValue();
		double b = t1.getValue();

		double lenVal = Math.abs(AlgoIntegralDefinite.numericIntegration(lengthCurve, a, b));
		length.setValue(lenVal);
	}

	@Override
	public void refreshCASResults() {
		// First derivative of curve f
		// use fast non-CAS version!
		algoCAS = new AlgoDerivative(cons, c, null, null, true, new EvalInfo(false));
		GeoCurveCartesianND c1 = (GeoCurveCartesianND) ((AlgoDerivative) algoCAS).getResult();
		cons.removeFromConstructionList(algoCAS);
		lengthCurve = new LengthCurve(c1);
	}
}
