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
import org.geogebra.common.kernel.algos.DrawInformationAlgo;
import org.geogebra.common.kernel.arithmetic.MyDouble;
import org.geogebra.common.kernel.arithmetic.NumberValue;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.geos.GeoBoolean;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoFunction;
import org.geogebra.common.kernel.geos.GeoNumberValue;
import org.geogebra.common.kernel.geos.GeoNumeric;

/**
 * Area between two functions (GeoFunction) f(x) and g(x) over an interval [a,
 * b]. The value equals Integral[f(x) - g(x), a, b] = Integral[f(x), a, b] -
 * Integral[g(x), a, b]
 *
 * @author Markus Hohenwarter
 */
public class AlgoIntegralFunctions extends AlgoElement
		implements DrawInformationAlgo, AlgoIntegralDefiniteInterface {

	private final GeoFunction f; // input
	private final GeoFunction g; // input
	private final NumberValue a; // input
	private final NumberValue b; // input
	private final GeoBoolean evaluate; // input
	private GeoNumeric n; // output n = integral(f(x) - g(x), x, a, b)

	private GeoNumeric intF;
	private GeoNumeric intG;

	/**
	 * @param cons
	 *            construction
	 * @param label
	 *            output label
	 * @param f
	 *            upper function
	 * @param g
	 *            lower function
	 * @param a
	 *            left bound
	 * @param b
	 *            right bound
	 */
	public AlgoIntegralFunctions(
			Construction cons,
			String label,
			GeoFunction f,
			GeoFunction g,
			GeoNumberValue a,
			GeoNumberValue b) {
		this(cons, label, f, g, a, b, null);
		n.setLabel(label);
	}

	/**
	 * @param cons
	 *            construction
	 * @param label
	 *            output label
	 * @param f
	 *            upper function
	 * @param g
	 *            lower function
	 * @param a
	 *            left bound
	 * @param b
	 *            right bound
	 * @param evaluate
	 *            true to evaluate, false = just shade
	 */
	public AlgoIntegralFunctions(
			Construction cons,
			String label,
			GeoFunction f,
			GeoFunction g,
			GeoNumberValue a,
			GeoNumberValue b,
			GeoBoolean evaluate) {
		super(cons);
		this.f = f;
		this.g = g;
		this.a = a;
		this.b = b;
		this.evaluate = evaluate;

		// helper algorithms for integral f and g
		AlgoIntegralDefinite algoInt = new AlgoIntegralDefinite(cons, f, a, b, evaluate);
		cons.removeFromConstructionList(algoInt);
		intF = algoInt.getIntegral();

		algoInt = new AlgoIntegralDefinite(cons, g, a, b, evaluate);
		cons.removeFromConstructionList(algoInt);
		intG = algoInt.getIntegral();

		// output: intF - intG
		n = new GeoNumeric(cons);

		setInputOutput(); // for AlgoElement
		compute();
		n.setDrawableNoSlider();
		n.setLabel(label);
	}

	/**
	 * @param f
	 *            lower function
	 * @param g
	 *            upper function
	 * @param a
	 *            left bound
	 * @param b
	 *            right bound
	 * @param evaluate
	 *            true to evaluate, false = just shade
	 */
	public AlgoIntegralFunctions(
			GeoFunction f, GeoFunction g, MyDouble a, MyDouble b, GeoBoolean evaluate) {
		super(f.getConstruction(), false);
		this.f = f;
		this.g = g;
		this.a = a;
		this.b = b;
		this.evaluate = evaluate;
	}

	@Override
	public Commands getClassName() {
		return Commands.IntegralBetween;
	}

	@Override
	public AlgoIntegralFunctions copy() {

		return new AlgoIntegralFunctions(
				f.copy(),
				g.copy(),
				new MyDouble(kernel, a.getDouble()),
				new MyDouble(kernel, b.getDouble()),
				evaluate == null ? null : evaluate.copy());
	}

	// for AlgoElement
	@Override
	protected void setInputOutput() {
		if (evaluate == null) {
			input = new GeoElement[4];
			input[0] = f;
			input[1] = g;
			input[2] = a.toGeoElement(cons);
			input[3] = b.toGeoElement(cons);
		} else {
			input = new GeoElement[5];
			input[0] = f;
			input[1] = g;
			input[2] = a.toGeoElement(cons);
			input[3] = b.toGeoElement(cons);
			input[4] = evaluate;
		}
		setOnlyOutput(n);
		setDependencies(); // done by AlgoElement
	}

	/**
	 * @return integral result
	 */
	public GeoNumeric getIntegral() {
		return n;
	}

	/**
	 * @return upper function
	 */
	public GeoFunction getF() {
		return f;
	}

	/**
	 * @return lower function
	 */
	public GeoFunction getG() {
		return g;
	}

	/**
	 * @return left bound
	 */
	public NumberValue getA() {
		return a;
	}

	/**
	 * @return right bound
	 */
	public NumberValue getB() {
		return b;
	}

	@Override
	public final void compute() {
		if (!f.isDefined() || !g.isDefined() || !a.isDefined() || !b.isDefined()) {
			n.setUndefined();
			return;
		}

		// return if it should not be evaluated (i.e. is shade-only)
		if (isShadeOnly()) {
			n.setValue(Double.NaN);
			return;
		}

		// Integral[f(x) - g(x), a, b] = Integral[f(x), a, b] - Integral[g(x),
		// a, b]
		n.setValue(intF.getValue() - intG.getValue());
	}

	@Override
	public boolean isShadeOnly() {
		return evaluate != null && !evaluate.getBoolean();
	}

	@Override
	public void replaceChildrenByValues(GeoElement geo) {
		f.replaceChildrenByValues(geo);
		g.replaceChildrenByValues(geo);
	}
}
