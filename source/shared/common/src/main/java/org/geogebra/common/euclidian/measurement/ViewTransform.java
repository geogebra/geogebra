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

package org.geogebra.common.euclidian.measurement;

import org.geogebra.common.euclidian.EuclidianView;

/**
 * Snapshot of the real world to screen transform of a view.
 * @param xZero Screen x-coordinate of the origin
 * @param yZero Screen y-coordinate of the origin
 * @param xscale Pixels per unit on the x-axis
 * @param yscale Pixels per unit on the y-axis
 */
record ViewTransform(double xZero, double yZero, double xscale, double yscale) {

	/**
	 * @param view EuclidianView
	 * @return The current transform of the view
	 */
	static ViewTransform of(EuclidianView view) {
		return new ViewTransform(view.getXZero(), view.getYZero(), view.getXscale(), view.getYscale());
	}

	double toScreenX(double xRW) {
		return xZero + xRW * xscale;
	}

	double toScreenY(double yRW) {
		return yZero - yRW * yscale;
	}
}
