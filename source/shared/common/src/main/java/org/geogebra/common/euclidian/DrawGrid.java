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

package org.geogebra.common.euclidian;

import org.geogebra.common.awt.GColor;
import org.geogebra.common.awt.GGraphics2D;
import org.geogebra.common.euclidian.background.DrawBackground;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.util.MyMath;

import com.google.j2objc.annotations.Weak;

/**
 * Helper class for drawing the grid
 *
 * @author zbynek
 *
 */
public class DrawGrid {
	/**
	 * Smallest distance between grid lines (in pixels) that is drawn. Closer lines would merge,
	 * and a tiny or negative distance would make the drawing loops (almost) endless.
	 */
	private static final double MIN_GRID_STEP_PIXELS = 1;
	/** Number of parts per major grid cell when the subgrid is shown. */
	private static final int SUBGRID_PARTS = 5;

	@Weak
	private final EuclidianView view;

	/**
	 *
	 * @param euclidianView
	 *            view
	 */
	public DrawGrid(EuclidianView euclidianView) {
		view = euclidianView;
	}

	/**
	 *
	 * @param g2
	 *            graphics
	 * @param xCrossPix
	 *            x crossing pixel
	 * @param yCrossPix
	 *            y crossing pixel
	 * @param subGrid
	 *            whether to draw subgrid
	 */
	protected void drawCartesianGrid(
			GGraphics2D g2, double xCrossPix, double yCrossPix, boolean subGrid) {
		double tickStepX = view.getXscale() * view.gridDistances[0];
		if (isDrawableGridStep(tickStepX)) {
			if (view.getXaxisLog()) {
				drawVerticalGridLog(g2, xCrossPix, yCrossPix);
			} else {
				boolean drawSubGrid = subGrid && isDrawableGridStep(tickStepX / SUBGRID_PARTS);
				drawVerticalGridLinear(g2, xCrossPix, yCrossPix, drawSubGrid);
			}
		}

		// horizontal grid lines
		double tickStepY = view.getYscale() * view.gridDistances[1];
		if (isDrawableGridStep(tickStepY)) {
			if (view.getYaxisLog()) {
				drawHorizontalGridLog(g2, xCrossPix, yCrossPix);
			} else {
				boolean drawSubGrid = subGrid && isDrawableGridStep(tickStepY / SUBGRID_PARTS);
				drawHorizontalGridLinear(g2, xCrossPix, yCrossPix, drawSubGrid);
			}
		}
	}

	/**
	 * @param stepPixels distance between neighboring grid lines in pixels
	 * @return whether grid lines with this distance should be drawn
	 */
	static boolean isDrawableGridStep(double stepPixels) {
		// also false for NaN
		return stepPixels >= MIN_GRID_STEP_PIXELS;
	}

	private void drawHorizontalGridLinear(
			GGraphics2D g2, double xCrossPix, double yCrossPix, boolean subGrid) {
		double tickStepY = view.getYscale() * view.gridDistances[1];
		double start = view.getYZero() % tickStepY;
		int topSubGrids = 0;

		// number of parts per major grid cell (split by subgrids)
		int n = 1;
		if (subGrid) {
			n = SUBGRID_PARTS;
			double smallStep = tickStepY / n;
			// start of subgrids
			start = view.getYZero() % smallStep;
			// start of grids
			double start2 = view.getYZero() % tickStepY;
			// number of subgrids at the top, above the highest main grid
			topSubGrids = Math.round((float) ((start2 - start) / smallStep));
		}

		final double left = view.positiveAxes[0] ? xCrossPix : 0;

		final double yAxisEnd =
				(view.positiveAxes[1] && yCrossPix < view.getHeight()) ? yCrossPix : view.getHeight();

		double pix;

		// draw main grid
		g2.setColor(view.getGridColor());
		g2.startGeneralPath();
		double startGrid = start + topSubGrids * tickStepY / n;
		pix = startGrid;
		for (int j = 0; pix <= yAxisEnd; j++) {
			drawHorizontalGridLine(g2, pix, left, yCrossPix);
			pix = startGrid + (j * tickStepY);
		}
		g2.endAndDrawGeneralPath();

		// draw sub grid
		g2.setColor(GColor.getSubGridColor(view.getGridColor()));
		g2.startGeneralPath();
		pix = start;
		for (int j = 0; pix <= yAxisEnd; j++) {
			if ((j - topSubGrids - 1) % n != 0) {
				// don't draw over main grid
				drawHorizontalGridLine(g2, pix, left, yCrossPix);
			}
			pix = start + (j * tickStepY / n);
		}
		g2.endAndDrawGeneralPath();
	}

	private void drawHorizontalGridLine(GGraphics2D g2, double pix, double left, double yCrossPix) {
		// don't draw the grid line x=0 if the y-axis is showing
		// or if it's too close (eg sticky axes)
		if (!view.showAxes[0] || Math.abs(pix - yCrossPix) > 2d) {
			addStraightLineToGeneralPath(g2, left, pix, view.getWidth(), pix);
		}
	}

	private void drawHorizontalGridLog(GGraphics2D g2, double xCrossPix, double yCrossPix) {
		double tickStepY = view.getYscale() * view.gridDistances[1];
		double start = view.getYZero() % tickStepY;
		double pix = 0;
		final double left = view.positiveAxes[0] ? xCrossPix : 0;
		final double yAxisEnd =
				(view.positiveAxes[1] && yCrossPix < view.getHeight()) ? yCrossPix : view.getHeight();
		double pow = MyMath.nextPrettyNumber(view.getYmin(), 1);
		g2.startGeneralPath();
		for (int j = 0; pix <= yAxisEnd; j++) {
			// don't draw the grid line x=0 if the y-axis is showing
			// or if it's too close (eg sticky axes)

			pix = view.toScreenCoordYd(pow);
			if (!view.showAxes[0] || Math.abs(pix - yCrossPix) > 2d) {

				// not hitting axis label, just draw it
				addStraightLineToGeneralPath(g2, left, pix, view.getWidth(), pix);
			}

			pix = start + (j * tickStepY);
			pow = pow * 10;
		}
		g2.endAndDrawGeneralPath();
	}

	private void drawVerticalGridLinear(
			GGraphics2D g2, double xCrossPix, double yCrossPix, boolean subGrid) {
		// vertical grid lines
		double tickStepX = view.getXscale() * view.gridDistances[0];
		double xAxisStartMajor = getFirstVisibleVerticalLineX(xCrossPix, tickStepX);
		double xAxisStart = xAxisStartMajor;
		int leftSubGrids = 0;

		// number of parts per major grid cell (split by subgrids)
		int n = 1;
		if (subGrid) {
			n = SUBGRID_PARTS;
			double smallStep = tickStepX / n;
			// start of subgrids
			xAxisStart = getFirstVisibleVerticalLineX(xCrossPix, smallStep);
			// number of subgrids on the left
			leftSubGrids = Math.round((float) ((xAxisStartMajor - xAxisStart) / smallStep));
		}

		final double yAxisEnd =
				(view.positiveAxes[1] && yCrossPix < view.getHeight()) ? yCrossPix : view.getHeight();
		final double bottom = view.positiveAxes[1] ? yAxisEnd : view.getHeight();
		double pix;

		// draw main grid
		g2.setColor(view.getGridColor());
		g2.startGeneralPath();
		double startGrid = xAxisStart + leftSubGrids * tickStepX / n;
		pix = startGrid;
		for (int i = 0; pix <= view.getWidth(); i++) {
			drawVerticalGridLine(g2, pix, bottom, xCrossPix, yCrossPix);
			pix = startGrid + (i * tickStepX);
		}
		g2.endAndDrawGeneralPath();

		// draw sub grid
		g2.setColor(GColor.getSubGridColor(view.getGridColor()));
		g2.startGeneralPath();
		pix = xAxisStart;
		for (int i = 1; pix <= view.getWidth(); i++) {
			if ((i - leftSubGrids - 1) % n != 0) {
				// don't draw over main grid
				drawVerticalGridLine(g2, pix, bottom, xCrossPix, yCrossPix);
			}
			pix = xAxisStart + (i * tickStepX / n);
		}
		g2.endAndDrawGeneralPath();
	}

	private double getFirstVisibleVerticalLineX(double xCrossPix, double stepX) {
		return (view.positiveAxes[0] && xCrossPix > 0)
				? xCrossPix + (((view.getXZero() - xCrossPix) % stepX) + stepX) % stepX
				: (view.getXZero() % stepX);
	}

	private void drawVerticalGridLine(
			GGraphics2D g2, double pix, double bottom, double xCrossPix, double yCrossPix) {
		// don't draw the grid line x=0 if the y-axis is showing
		// or if it's too close (eg sticky axes)
		if (!view.showAxes[1] || Math.abs(pix - xCrossPix) > 2d) {
			if (view.axesLabelsPositionsX.contains((int) (pix + Kernel.MIN_PRECISION))) {
				// hits axis label, draw in 2 sections
				drawLineAvoidingLabelsV(g2, pix, 0, pix, bottom, yCrossPix);
			} else {
				// not hitting axis label, just draw it
				addStraightLineToGeneralPath(g2, pix, 0, pix, bottom);
			}
		}
	}

	private void drawVerticalGridLog(GGraphics2D g2, double xCrossPix, double yCrossPix) {
		// vertical grid lines
		double tickStepX = view.getXscale() * view.gridDistances[0];
		final double xAxisStart = (view.positiveAxes[0] && xCrossPix > 0)
				? xCrossPix + (((view.getXZero() - xCrossPix) % tickStepX) + tickStepX) % tickStepX
				: (view.getXZero() % tickStepX);

		final double yAxisEnd =
				(view.positiveAxes[1] && yCrossPix < view.getHeight()) ? yCrossPix : view.getHeight();
		final double bottom = view.positiveAxes[1] ? yAxisEnd : view.getHeight();
		double pix = 0;
		double pow = MyMath.nextPrettyNumber(view.getYmin(), 1);
		g2.startGeneralPath();
		for (int i = 0; pix <= view.getWidth(); i++) {
			// don't draw the grid line x=0 if the y-axis is showing
			// or if it's too close (eg sticky axes)

			pix = view.toScreenCoordXd(pow);

			if (!view.showAxes[1] || Math.abs(pix - xCrossPix) > 2d) {
				if (view.axesLabelsPositionsX.contains((int) (pix + Kernel.MIN_PRECISION))) {

					// hits axis label, draw in 2 sections
					drawLineAvoidingLabelsV(g2, pix, 0, pix, bottom, yCrossPix);
				} else {
					// not hitting axis label, just draw it
					addStraightLineToGeneralPath(g2, pix, 0, pix, bottom);
				}
			}
			pow = pow * 10;
			pix = xAxisStart + (i * tickStepX);
		}
		g2.endAndDrawGeneralPath();
	}

	private void drawLineAvoidingLabelsV(
			GGraphics2D g2, double x1, double y1, double x2, double y2, double yCrossPix) {

		if (yCrossPix > y1 && yCrossPix < y2) {
			// split in 2
			addStraightLineToGeneralPath(g2, x1, y1, x2, yCrossPix);

			addStraightLineToGeneralPath(g2, x1, yCrossPix + view.xLabelHeights + 5, x2, y2);

		} else {
			addStraightLineToGeneralPath(g2, x1, y1, x2, y2);
		}
	}

	private static void addStraightLineToGeneralPath(
			GGraphics2D g2, double x1, double y1, double x2, double y2) {
		g2.addStraightLineToGeneralPath(x1, y1, x2, y2);
	}

	protected void drawDotsGrid(GGraphics2D g2, double xCrossPix, double yCrossPix) {
		double tickStepX = view.getXscale() * view.gridDistances[0];
		double tickStepY = view.getYscale() * view.gridDistances[1];
		double startX = getFirstVisibleVerticalLineX(xCrossPix, tickStepX);
		double startY = (view.getYZero() % tickStepY) - tickStepY;
		double endX = view.getWidth();
		double endY =
				(view.positiveAxes[1] && yCrossPix < view.getHeight()) ? yCrossPix : view.getHeight();

		DrawBackground.drawDots(
				g2, startX, endX, startY, endY, tickStepX, tickStepY, view.getSettings());
	}
}
