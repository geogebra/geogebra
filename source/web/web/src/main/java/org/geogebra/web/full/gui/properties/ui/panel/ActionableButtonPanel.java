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

package org.geogebra.web.full.gui.properties.ui.panel;

import static org.geogebra.common.properties.PropertyView.ActionableButtonRow;

import java.util.List;

import org.geogebra.web.html5.gui.view.button.StandardButton;
import org.gwtproject.user.client.ui.FlowPanel;
import org.gwtproject.user.client.ui.Widget;

public final class ActionableButtonPanel extends FlowPanel {

	/**
	 * Create the actionable button panel
	 * @param actionableButtonRow {@link ActionableButtonRow}
	 * @param widgets List of focusable widgets
	 */
	public ActionableButtonPanel(ActionableButtonRow actionableButtonRow, List<Widget> widgets) {
		addStyleName("actionableButtonPanel");
		buildGUI(actionableButtonRow, widgets);
	}

	private void buildGUI(ActionableButtonRow actionableButtonRow, List<Widget> widgets) {
		for (int i = 0; i < actionableButtonRow.count(); i++) {
			StandardButton button = new StandardButton(actionableButtonRow.getLabel(i));
			button.addStyleName(actionableButtonRow.getStyleName(i));
			int finalI = i;
			button.addFastClickHandler(source -> actionableButtonRow.performAction(finalI));
			add(button);
			widgets.add(button);
		}
	}
}
