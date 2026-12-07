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

package org.geogebra.web.html5.gui.accessibility;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.geogebra.common.gui.SliderInput;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.web.html5.gui.BaseWidgetFactory;
import org.geogebra.web.html5.main.AppW;
import org.geogebra.web.html5.util.sliderPanel.SliderW;

/**
 * Accessibility wrapper for graphics view controls
 */
public class AccessibleGraphicsView implements AccessibleWidget, HasSliders {

	private final AccessibilityView view;
	private final AppW app;
	private final List<SliderInput> sliderTypes =
			new ArrayList<>(Arrays.asList(SliderInput.ROTATE_Z, SliderInput.TILT));
	private final List<SliderW> sliders = new ArrayList<>();
	// TODO add toggle button for animation, fullscreen button

	/**
	 * @param app           application
	 * @param sliderFactory slider factory
	 * @param view          accessibility view
	 */
	public AccessibleGraphicsView(
			AppW app, BaseWidgetFactory sliderFactory, final AccessibilityView view) {
		this.app = app;
		this.view = view;
		for (int i = 0; i < sliderTypes.size(); i++) {
			sliders.add(WidgetFactory.makeSlider(i, this, sliderFactory));
		}
		update();
	}

	@Override
	public List<SliderW> getWidgets() {
		return sliders;
	}

	private void updateNumericRange(SliderW range, SliderInput input) {
		range.setMinimum(input.getMin());
		range.setMaximum(input.getMax());
		range.setStep(1);
		double value = getInitialValue(input);
		range.setValue(value);
		view.updateValueText(range, value, "degrees");
	}

	private double getInitialValue(SliderInput slider) {
		if (slider == SliderInput.ROTATE_Z) {
			return app.getEuclidianView3D().getAngleA();
		}
		if (slider == SliderInput.TILT) {
			return app.getEuclidianView3D().getAngleB();
		}
		return 0;
	}

	@Override
	public void onValueChange(int index, double value) {
		SliderInput input = sliderTypes.get(index);
		sliderChange(value - getInitialValue(input), input);
		sliders.get(index).getElement().focus();
		view.updateValueText(sliders.get(index), value, "degrees");
	}

	@Override
	public void update() {
		for (int i = 0; i < sliderTypes.size(); i++) {
			updateNumericRange(sliders.get(i), sliderTypes.get(i));
			sliders.get(i).getElement().setTitle(sliderTypes.get(i).getDescription());
		}
	}

	@Override
	public void setFocus(boolean focus) {
		if (!sliders.isEmpty()) {
			sliders.get(0).setFocus(focus);
		}
	}

	private void sliderChange(double step, SliderInput input) {
		if (input == SliderInput.ROTATE_Z) {
			app.getEuclidianView3D().rememberOrigins();
			app.getEuclidianView3D().shiftRotAboutZ(step);
			app.getEuclidianView3D().repaintView();
		}
		if (input == SliderInput.TILT) {
			app.getEuclidianView3D().rememberOrigins();
			app.getEuclidianView3D().shiftRotAboutY(step);
			app.getEuclidianView3D().repaintView();
		}
	}

	@Override
	public boolean isCompatible(GeoElement geo) {
		return true;
	}
}
