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

import java.util.ArrayList;

import org.apache.commons.math3.ode.FirstOrderDifferentialEquations;
import org.apache.commons.math3.ode.FirstOrderIntegrator;
import org.apache.commons.math3.ode.nonstiff.ClassicalRungeKuttaIntegrator;
import org.apache.commons.math3.ode.sampling.StepHandler;
import org.apache.commons.math3.ode.sampling.StepInterpolator;
import org.geogebra.common.kernel.Construction;
import org.geogebra.common.kernel.MyPoint;
import org.geogebra.common.kernel.SegmentType;
import org.geogebra.common.kernel.algos.AlgoElement;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoFunctionable;
import org.geogebra.common.kernel.geos.GeoLocus;
import org.geogebra.common.kernel.geos.GeoNumeric;
import org.geogebra.common.util.DoubleUtil;
import org.geogebra.common.util.debug.Log;

/**
 * Algorithm for second order ODEs
 */
public class AlgoSolveODE2 extends AlgoElement {
	// input
	private final GeoFunctionable b;
	private final GeoFunctionable c;
	private final GeoFunctionable f;
	private final GeoNumeric x;
	private final GeoNumeric y;
	private final GeoNumeric yDot;
	private final GeoNumeric end;
	private final GeoNumeric step;
	// output
	private final GeoLocus locus;
	/** points of the locus */
	ArrayList<MyPoint> al;

	/**
	 * SolveODE[ &lt;b(x)&gt;, &lt;c(x)&gt;, &lt;f(x)&gt;, &lt;Start x&gt;, &lt;Start y&gt;,
	 * &lt;Start y'&gt;, &lt;End x&gt;, &lt;Step&gt;]
	 *
	 * @param cons
	 *            construction
	 * @param label
	 *            label for output
	 * @param b
	 *            b
	 * @param c
	 *            c
	 * @param f
	 *            function
	 * @param x
	 *            start x
	 * @param y
	 *            start y
	 * @param yDot
	 *            start y'
	 * @param end
	 *            end parameter
	 * @param step
	 *            step
	 */
	public AlgoSolveODE2(
			Construction cons,
			String label,
			GeoFunctionable b,
			GeoFunctionable c,
			GeoFunctionable f,
			GeoNumeric x,
			GeoNumeric y,
			GeoNumeric yDot,
			GeoNumeric end,
			GeoNumeric step) {
		super(cons);
		this.b = b;
		this.c = c;
		this.f = f;
		this.x = x;
		this.y = y;
		this.yDot = yDot;
		this.end = end;
		this.step = step;

		locus = new GeoLocus(cons);
		setInputOutput(); // for AlgoElement
		compute();
		locus.setLabel(label);
	}

	@Override
	public Commands getClassName() {
		return Commands.SolveODE;
	}

	// for AlgoElement
	@Override
	protected void setInputOutput() {
		input = new GeoElement[8];

		input[0] = b.toGeoElement();
		input[1] = c.toGeoElement();
		input[2] = f.toGeoElement();
		input[3] = x;
		input[4] = y;
		input[5] = yDot;
		input[6] = end;
		input[7] = step;

		setOnlyOutput(locus);
		setDependencies(); // done by AlgoElement
	}

	/**
	 * @return resulting locus
	 */
	public GeoLocus getResult() {
		return locus;
	}

	@Override
	public final void compute() {
		if (!b.isDefined()
				|| !c.isDefined()
				|| !f.isDefined()
				|| !x.isDefined()
				|| !y.isDefined()
				|| !yDot.isDefined()
				|| !step.isDefined()
				|| !end.isDefined()
				|| DoubleUtil.isZero(step.getDouble())) {
			locus.setUndefined();
			return;
		}

		// g.clear();
		if (al == null) {
			al = new ArrayList<>();
		} else {
			al.clear();
		}

		FirstOrderIntegrator integrator = new ClassicalRungeKuttaIntegrator(step.getDouble());
		FirstOrderDifferentialEquations ode;

		ode = new ODE2(b, c, f);
		integrator.addStepHandler(stepHandler);

		// boolean oldState = cons.isSuppressLabelsActive();
		// cons.setSuppressLabelCreation(true);
		// g.add(new GeoPoint(cons, null, x.getDouble(), y.getDouble(), 1.0));
		al.add(new MyPoint(x.getDouble(), y.getDouble(), SegmentType.MOVE_TO));
		// cons.setSuppressLabelCreation(oldState);

		double[] yy2 = new double[] {y.getDouble(), yDot.getDouble()}; // initial
		// state
		try {
			integrator.integrate(ode, x.getDouble(), yy2, end.getDouble(), yy2);
		} catch (RuntimeException e) {
			// catches ArithmeticException, IllegalStateException and
			// ArithmeticException
			Log.debug(e);
		}

		locus.setPoints(al);

		locus.setDefined(true);
	}

	private final StepHandler stepHandler = new StepHandler() {

		@Override
		public void init(double t0, double[] y0, double t) {
			// Log.error("unimplemented");
		}

		@Override
		public void handleStep(StepInterpolator interpolator, boolean isLast) {
			double t = interpolator.getCurrentTime();
			double[] y1 = interpolator.getInterpolatedState();
			al.add(new MyPoint(t, y1[0], SegmentType.LINE_TO));
		}
	};

	// integrator.addStepHandler(stepHandler);

	private static final class ODE2 implements FirstOrderDifferentialEquations {

		private final GeoFunctionable b;
		private final GeoFunctionable c;
		private final GeoFunctionable f;

		private ODE2(GeoFunctionable b, GeoFunctionable c, GeoFunctionable f) {
			this.b = b;
			this.c = c;
			this.f = f;
		}

		@Override
		public int getDimension() {
			return 2;
		}

		/*
		 * Transform 2nd order into 2 linked first order y0'' + b y0' + c y0 =
		 * f(x) substitute y0' = y1 (1) y1' + b y1 + c y = f(x) y1' = f(x) - b
		 * y1 - c y0 (2)
		 */

		@Override
		public void computeDerivatives(double t, double[] y, double[] yDot) {

			yDot[0] = y[1]; // (1)
			yDot[1] = f.value(t) - b.value(t) * y[1] - c.value(t) * y[0]; // (2)
		}
	}
}
