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

package org.geogebra.web.full.gui.components.radiobutton;

import org.geogebra.common.gui.SetLabels;
import org.geogebra.common.main.Localization;
import org.geogebra.web.html5.gui.BaseWidgetFactory;
import org.geogebra.web.html5.gui.util.AriaHelper;
import org.geogebra.web.html5.gui.util.Dom;
import org.gwtproject.user.client.ui.FlowPanel;
import org.gwtproject.user.client.ui.Label;
import org.gwtproject.user.client.ui.SimplePanel;

public final class ComponentRadioButton<T> extends FlowPanel implements SetLabels {
	private boolean disabled = false;
	private boolean selected;
	private final Label radioLabel;
	private final String ggbTransKey;
	private final T value;
	private final Localization loc;
	private Runnable callback;

	/**
	 * Default constructor.
	 * @param loc - localization
	 * @param data - data
	 * @param pos position in radio button group
	 * @param size size of radio button group
	 */
	public ComponentRadioButton(Localization loc, RadioButtonData<T> data, int pos, int size) {
		setDisabled(data.isDisabled());
		this.ggbTransKey = data.getLabel();
		this.value = data.getValue();
		this.loc = loc;

		addStyleName("radioButton");
		FlowPanel radioBg = new FlowPanel();
		radioBg.addStyleName("radioBg");
		radioBg.addStyleName("ripple");
		add(radioBg);

		SimplePanel outerCircle = new SimplePanel();
		outerCircle.addStyleName("outerCircle");
		radioBg.add(outerCircle);

		SimplePanel innerCircle = new SimplePanel();
		innerCircle.addStyleName("innerCircle");
		radioBg.add(innerCircle);

		radioLabel = BaseWidgetFactory.INSTANCE.newPrimaryText(loc.getMenu(data.getLabel()), null);
		add(radioLabel);

		Dom.addEventListener(this.getElement(), "click", evt -> {
			if (!disabled) {
				if (callback != null) {
					callback.run();
				}
			}
		});

		addAccessibilityInfo(pos, size);
	}

	private void addAccessibilityInfo(int pos, int size) {
		AriaHelper.setTabIndex(this, pos == 0 ? 0 : -1);
		AriaHelper.setRole(this, "radio");
		AriaHelper.setPositionInfo(this, pos + "", size + "");
	}

	/**
	 * callback on click
	 * @param callback - callback
	 */
	public void setCallback(Runnable callback) {
		this.callback = callback;
	}

	/**
	 * set disabled state of radio button
	 * @param isDisabled - true if should be disabled
	 */
	public void setDisabled(boolean isDisabled) {
		disabled = isDisabled;
		Dom.toggleClass(this, "disabled", disabled);
	}

	/**
	 * set selected state of radio button
	 * @param isSelected - true if should be selected
	 */
	public void setSelected(boolean isSelected) {
		selected = isSelected;
		AriaHelper.setChecked(this, isSelected);
		if (!this.getStyleName().contains("selected") && isSelected) {
			addStyleName("selected");
		}
		if (!isSelected) {
			removeStyleName("selected");
		}
	}

	public boolean isSelected() {
		return selected;
	}

	@Override
	public void setLabels() {
		radioLabel.setText(loc.getMenu(ggbTransKey));
		AriaHelper.setLabel(this, loc.getMenu(ggbTransKey));
	}

	public T getValue() {
		return value;
	}
}
