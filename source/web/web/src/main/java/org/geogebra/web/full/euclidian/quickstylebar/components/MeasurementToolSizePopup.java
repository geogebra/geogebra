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

package org.geogebra.web.full.euclidian.quickstylebar.components;

import java.util.function.Consumer;

import org.geogebra.common.euclidian.measurement.MeasurementToolSizeMode;
import org.geogebra.web.full.gui.menubar.MainMenu;
import org.geogebra.web.full.javax.swing.GPopupMenuW;
import org.geogebra.web.html5.gui.menu.AriaMenuItem;
import org.geogebra.web.html5.gui.view.IconSpec;
import org.geogebra.web.html5.main.AppW;
import org.geogebra.web.html5.main.general.GeneralIcon;

/**
 * Menu to choose the size mode of a measurement tool; highlights the active mode.
 */
public final class MeasurementToolSizePopup extends GPopupMenuW {

	/**
	 * @param app Application
	 * @param activeMode Size mode to highlight
	 * @param onSelect Called with the size mode chosen by the user
	 */
	public MeasurementToolSizePopup(
			AppW app, MeasurementToolSizeMode activeMode, Consumer<MeasurementToolSizeMode> onSelect) {
		super(app);
		addSizeItem(
				GeneralIcon.MATCH_SCALE,
				"MatchScale",
				MeasurementToolSizeMode.MATCH_SCALE,
				activeMode,
				onSelect);
		addSizeItem(
				GeneralIcon.FLEXIBLE_SIZE,
				"FlexibleSize",
				MeasurementToolSizeMode.FLEXIBLE,
				activeMode,
				onSelect);
	}

	private void addSizeItem(
			GeneralIcon icon,
			String translationKey,
			MeasurementToolSizeMode mode,
			MeasurementToolSizeMode activeMode,
			Consumer<MeasurementToolSizeMode> onSelect) {
		IconSpec iconSpec = getApp().getGeneralIconResource().getImageResource(icon);
		AriaMenuItem item = MainMenu.getMenuBarItem(
				iconSpec, getApp().getLocalization().getMenu(translationKey), () -> onSelect.accept(mode));
		addItem(item);
		if (mode == activeMode) {
			item.addStyleName("selectedValue");
		}
	}
}
