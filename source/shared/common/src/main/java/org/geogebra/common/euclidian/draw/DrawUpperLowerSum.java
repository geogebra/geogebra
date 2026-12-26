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

package org.geogebra.common.euclidian.draw;

import org.geogebra.common.awt.GGraphics2D;
import org.geogebra.common.awt.GRectangle;
import org.geogebra.common.euclidian.Drawable;
import org.geogebra.common.euclidian.EuclidianView;
import org.geogebra.common.euclidian.GeneralPathClipped;
import org.geogebra.common.kernel.algos.AlgoFunctionAreaSums;
import org.geogebra.common.kernel.arithmetic.NumberValue;
import org.geogebra.common.kernel.geos.GeoNumeric;
import org.geogebra.common.util.debug.Log;

/**
 * Draws upper / lower sum of a GeoFunction
 *
 * @author Markus Hohenwarter
 */
public class DrawUpperLowerSum extends Drawable {

	private final GeoNumeric sum;
	private NumberValue a;
	private NumberValue b; // interval borders

	private boolean isVisible;
	private boolean labelVisible;
	private AlgoFunctionAreaSums algo;
	private GeneralPathClipped gp;
	private final double[] coords = new double[2];
	private boolean trapeziums;
	private boolean histogram;

	/**
	 * Creates graphical representation of the sum / barchart /...
	 *
	 * @param view
	 *            Euclidian view to be drawn into
	 * @param n
	 *            The sum / barchart / boxplot / histogram to be drawn
	 */
	public DrawUpperLowerSum(EuclidianView view, GeoNumeric n) {
		this.view = view;
		sum = n;
		geo = n;

		n.setDrawable(true);

		init();
		update();
	}

	private void init() {
		algo = (AlgoFunctionAreaSums) geo.getDrawAlgorithm();
		this.trapeziums = algo.useTrapeziums();
		this.histogram = algo.isHistogram();
		a = algo.getA();
		b = algo.getB();
	}

	@Override
	public final void update() {
		isVisible = geo.isEuclidianVisible() && geo.getDrawAlgorithm() != null;
		if (!isVisible) {
			// the draw algorithm is gone if it was removed (on iOS the parent algorithm
			// reference is weak, so it becomes null once the removed algorithm is freed)
			return;
		}
		if (!geo.getDrawAlgorithm().equals(geo.getParentAlgorithm())) {
			init();
		}
		labelVisible = geo.isLabelVisible();
		updateStrokes(sum);

		if (gp == null) {
			gp = new GeneralPathClipped(view);
		}
		gp.resetWithThickness(geo.getLineThickness());
		if (histogram) {
			updateBarChart();
			return;
		}

		// init gp
		double aRW = a.getDouble();
		double bRW = b.getDouble();

		double ax = view.toScreenCoordXd(aRW);
		double bx = view.toScreenCoordXd(bRW);
		double y0 = view.getYZero();

		// plot upper/lower sum rectangles
		int N = algo.getIntervals();
		double[] leftBorder = algo.getLeftBorder();
		double[] yval = algo.getValues();

		// first point
		double x = ax;
		double y = y0;
		gp.moveTo(x, y);
		for (int i = 0; i < N; i++) {
			coords[0] = leftBorder[i];
			coords[1] = yval[i];
			view.toScreenCoords(coords);

			/*
			 * removed - so that getBounds() works // avoid too big y values if
			 * (coords[1] < 0 && !trapeziums) { coords[1] = -1; } else if
			 * (coords[1] > view.height && !trapeziums) { coords[1] =
			 * view.height + 1; }
			 */

			x = coords[0];

			if (trapeziums) {
				gp.lineTo(x, coords[1]); // top
			} else {
				gp.lineTo(x, y); // top
			}

			gp.lineTo(x, y0); // RHS
			gp.moveTo(x, y);
			y = coords[1];
			gp.moveTo(x, y0);
			gp.lineTo(x, y);
		}
		if (trapeziums) {
			coords[0] = leftBorder[N];
			coords[1] = yval[N];
			view.toScreenCoords(coords);
			gp.lineTo(bx, coords[1]); // last bar: top
		} else {
			gp.lineTo(bx, y); // last bar: top
		}

		if (histogram) {
			gp.moveTo(bx, y0);
		} else {
			gp.lineTo(bx, y0); // last bar: right
		}

		gp.lineTo(ax, y0); // all bars, along bottom

		// gp on screen?
		if (!view.intersects(gp.getGeneralPath())) {
			isVisible = false;
			// don't return here to make sure that getBounds() works for
			// offscreen points too
		}

		if (labelVisible) {
			xLabel = (int) Math.round((ax + bx) / 2) - 6;
			yLabel = (int) view.getYZero() - view.getFontSize();
			labelDesc = geo.getLabelDescription();
			addLabelOffset();
		}
	}

	private void updateBarChart() {
		double base = view.getYZero();

		int N = algo.getIntervals();
		double[] leftBorder = algo.getLeftBorder();
		double[] yval = algo.getValues();

		gp.moveTo(view.toScreenCoordXd(leftBorder[0]), base);

		for (int i = 0; i < N - 1; i++) {

			double x0 = view.toScreenCoordXd(leftBorder[i]);
			double height = view.toScreenCoordYd(yval[i]);
			double x1 = view.toScreenCoordXd(leftBorder[i + 1]);

			gp.lineTo(x0, height); // up
			gp.lineTo(x1, height); // along
			gp.lineTo(x1, base); // down
		}

		gp.lineTo(view.toScreenCoordXd(leftBorder[0]), base);

		// gp on screen?
		if (!view.intersects(gp.getGeneralPath())) {
			isVisible = false;
			// don't return here to make sure that getBounds() works for
			// offscreen points too
		}

		if (labelVisible) {
			xLabel =
					(view.toScreenCoordX(leftBorder[0]) + view.toScreenCoordX(leftBorder[N - 1])) / 2 - 6;
			yLabel = (int) view.getYZero() - view.getFontSize();
			labelDesc = geo.getLabelDescription();
			addLabelOffset();
		}
	}

	@Override
	public final void draw(GGraphics2D g2) {
		if (isVisible) {
			try {
				if (isHighlighted()) {
					g2.setPaint(sum.getSelColor());
					g2.setStroke(selStroke);
					gp.draw(g2);
				}
			} catch (Exception e) {
				Log.debug(e.getMessage());
			}

			try {
				fill(g2, gp.getGeneralPath()); // fill using default/hatching/image as
				// appropriate
			} catch (Exception e) {
				Log.debug(e);
			}

			try {
				if (geo.getLineThickness() > 0) {
					g2.setPaint(getObjectColor());
					g2.setStroke(objStroke);
					gp.draw(g2);
				}
			} catch (Exception e) {
				Log.debug(e.getMessage());
			}

			if (labelVisible) {
				g2.setFont(view.getFontConic());
				g2.setPaint(geo.getLabelColor());
				drawLabel(g2);
			}
		}
	}

	@Override
	public final boolean hit(int x, int y, int hitThreshold) {
		return gp != null && (gp.contains(x, y) || gp.intersects(x - 3, y - 3, 6, 6));
	}

	@Override
	public final boolean isInside(GRectangle rect) {
		return false;
	}

	@Override
	public boolean intersectsRectangle(GRectangle rect) {
		return gp != null && gp.intersects(rect);
	}

	/**
	 * Returns the bounding box of this Drawable in screen coordinates.
	 */
	@Override
	public final GRectangle getBounds() {
		if (!geo.isDefined() || !geo.isEuclidianVisible() || gp == null) {
			return null;
		}
		return gp.getBounds();
	}
}
