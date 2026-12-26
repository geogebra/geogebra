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

package org.geogebra.common.euclidian.smallscreen;

import org.geogebra.common.euclidian.EuclidianView;
import org.geogebra.common.kernel.geos.GeoNumeric;
import org.geogebra.common.util.DoubleUtil;
import org.geogebra.common.util.debug.Log;

/**
 * Adjusts slider position on file load
 */
public class AdjustSlider extends AdjustWidget {
	private final GeoNumeric number;
	private final boolean horizontal;

	static final int MARGIN_X = 15;
	static final int MARGIN_Y = 15;
	private double x;
	private double y;
	private final Double origX;
	private final Double origY;
	private double width;
	private final double origWidth;

	/**
	 * @param num
	 *            slider
	 * @param view
	 *            view
	 */
	public AdjustSlider(GeoNumeric num, EuclidianView view) {
		super(view);

		this.number = num;

		x = number.getSliderX();
		origX = number.getOrigSliderX();

		y = number.getSliderY();
		origY = number.getOrigSliderY();

		width = number.getSliderWidth();
		origWidth = number.getOrigSliderWidth() == null ? 0 : number.getOrigSliderWidth();

		horizontal = number.isSliderHorizontal();
	}

	@Override
	public boolean isOnScreen() {
		return horizontal ? isHSliderOnScreen() : isVSliderOnScreen();
	}

	private boolean isHSliderOnScreen() {
		if (origX == null) {
			return true;
		}

		return DoubleUtil.isEqual(x, origX)
				&& origX + origWidth < view.getWidth()
				&& DoubleUtil.isEqual(origWidth, width)
				&& DoubleUtil.isEqual(y, origY)
				&& origY < view.getHeight();
	}

	private boolean isVSliderOnScreen() {
		if (origY == null) {
			Log.debug("VSlider " + number.getLabelSimple() + " is ON screen");
			return true;
		}

		if (DoubleUtil.isEqual(x, origX)
				&& origX < view.getViewWidth() - MARGIN_X
				&& DoubleUtil.isEqual(y, origY)
				&& origY < view.getViewHeight() - MARGIN_Y
				&& origY - origWidth > 0
				&& DoubleUtil.isEqual(origWidth, width)) {
			Log.debug("VSlider " + number.getLabelSimple() + " is ON screen");
			return true;
		}
		Log.debug("VSlider " + number.getLabelSimple() + " is OFF screen");
		return false;
	}

	@Override
	public void apply() {
		if (isOnScreen()) {
			return;
		}

		double ratio = horizontal ? ratioX : ratioY;

		if (ratio > 1) {
			return;
		}

		x = Math.round(origX * ratioX);
		y = Math.round(origY * ratioY);
		if (horizontal) {
			adjustToRight();
		} else {
			adjustToTop();
		}

		if (width > view.getViewWidth() || width != origWidth) {
			width = Math.round(origWidth * ratio);
			number.setSliderWidth(width, false);
		}
		number.setSliderLocation(x, y, true);
	}

	protected void setDefaultRatio() {
		ratioX = 1;
		ratioY = 1;
	}

	private void adjustToRight() {
		if (x + width > view.getViewWidth()) {
			x = Math.max(0, view.getViewWidth() - width - MARGIN_X);
		}

		int maxY = view.getViewHeight() - AdjustSlider.MARGIN_Y;

		if (y > maxY) {
			y = maxY;
		}
		Log.debug("[AS] slider " + number.getLabelSimple() + " y: " + y + " maxY: " + maxY);
	}

	private void adjustToTop() {
		if (y - width < 0) {
			y = width + MARGIN_Y;
		}

		int maxX = view.getViewWidth() - MARGIN_X;
		if (x > maxX) {
			x = maxX;
		}
	}

	/**
	 * Makes a slider onScreen with no scaling enabled.
	 *
	 * @param num
	 *            The geo represents the slider.
	 * @param view
	 *            The view to adjust the slider on.
	 */
	public static void ensureOnScreen(GeoNumeric num, EuclidianView view) {
		AdjustSlider adjust = new AdjustSlider(num, view);
		adjust.setDefaultRatio();
		adjust.apply();
	}
}
