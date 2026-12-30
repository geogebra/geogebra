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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.geogebra.common.main.Localization;
import org.geogebra.common.properties.ActionableProperty;
import org.geogebra.common.properties.PropertyView;
import org.geogebra.common.properties.PropertyView.ActionableButtonRow;
import org.geogebra.common.properties.impl.collections.ActionablePropertyCollection;
import org.geogebra.common.properties.impl.general.RestoreSettingsAction;
import org.geogebra.common.properties.impl.general.SaveSettingsAction;
import org.geogebra.test.annotation.Issue;
import org.geogebra.web.full.main.AppWFull;
import org.geogebra.web.html5.gui.view.button.StandardButton;
import org.geogebra.web.test.AppMocker;
import org.geogebra.web.test.GgbMockitoTestRunner;
import org.gwtproject.user.client.ui.Label;
import org.gwtproject.user.client.ui.Widget;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(GgbMockitoTestRunner.class)
public class ActionableButtonPanelTest {

	private ActionableButtonRow saveRestoreRow;

	@Before
	public void setUp() {
		AppWFull app = AppMocker.mockGraphing();
		Localization loc = app.getLocalization();
		ActionablePropertyCollection<ActionableProperty> collection =
				new ActionablePropertyCollection<>(
						loc, List.of(new SaveSettingsAction(app, loc), new RestoreSettingsAction(app, loc)));
		saveRestoreRow = (ActionableButtonRow) PropertyView.of(collection);
	}

	@Test
	@Issue("MOW-1971")
	public void saveAndRestoreButtonsShouldBeRegisteredForTabbing() {
		List<Widget> focusableWidgets = new ArrayList<>();
		ActionableButtonPanel panel = new ActionableButtonPanel(saveRestoreRow, focusableWidgets);

		assertEquals(2, focusableWidgets.size());
		for (int i = 0; i < focusableWidgets.size(); i++) {
			Widget widget = focusableWidgets.get(i);
			assertTrue(widget instanceof StandardButton);
			assertEquals(saveRestoreRow.getLabel(i), ((StandardButton) widget).getLabel());
			assertSame(panel.getWidget(i), widget);
		}
	}

	@Test
	@Issue("MOW-1971")
	public void buttonsShouldBeAppendedAfterPreviousFocusableWidgets() {
		Widget previous = new Label("Font Size");
		List<Widget> focusableWidgets = new ArrayList<>(List.of(previous));
		new ActionableButtonPanel(saveRestoreRow, focusableWidgets);

		assertEquals(3, focusableWidgets.size());
		assertSame(previous, focusableWidgets.get(0));
	}
}
