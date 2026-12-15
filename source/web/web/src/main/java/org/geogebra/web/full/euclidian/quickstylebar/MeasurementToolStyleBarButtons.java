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

package org.geogebra.web.full.euclidian.quickstylebar;

import java.util.List;

import org.geogebra.common.euclidian.measurement.MeasurementController;
import org.geogebra.web.full.euclidian.quickstylebar.components.MeasurementToolSizePopup;
import org.geogebra.web.full.gui.toolbar.mow.toolbox.components.IconButton;
import org.geogebra.web.html5.gui.GPopupPanel;
import org.geogebra.web.html5.gui.util.AriaHelper;
import org.geogebra.web.html5.gui.view.IconSpec;
import org.geogebra.web.html5.main.AppW;
import org.geogebra.web.html5.main.general.GeneralIcon;
import org.geogebra.web.html5.util.TestHarness;
import org.gwtproject.user.client.ui.Widget;
import org.jspecify.annotations.Nullable;

/**
 * Quick style bar buttons for the ruler and the triangle protractor:
 * a pin toggle and a button opening the size mode menu.
 */
public final class MeasurementToolStyleBarButtons {
	private final AppW appW;
	private final MeasurementController controller;
	private final Widget styleBar;
	private final Runnable onSizeModeChanged;
	private @Nullable MeasurementToolSizePopup sizePopup;

	/**
	 * @param appW Application
	 * @param controller Measurement tool controller
	 * @param styleBar Style bar the buttons are added to
	 * @param onSizeModeChanged Called after the size mode of the tool changed
	 */
	public MeasurementToolStyleBarButtons(
			AppW appW, MeasurementController controller, Widget styleBar, Runnable onSizeModeChanged) {
		this.appW = appW;
		this.controller = controller;
		this.styleBar = styleBar;
		this.onSizeModeChanged = onSizeModeChanged;
	}

	/**
	 * @return Pin toggle and size button
	 */
	public List<IconButton> createButtons() {
		return List.of(createPinButton(), createSizeButton());
	}

	/**
	 * Closes the size mode menu if open.
	 */
	public void closePopup() {
		if (sizePopup != null) {
			sizePopup.hideMenu();
		}
	}

	private IconButton createPinButton() {
		IconButton pinButton =
				new IconButton(appW, null, getIcon(GeneralIcon.MEASUREMENT_PIN), "PinToCanvas");
		TestHarness.setAttr(pinButton, "measurementPinButton");
		pinButton.setActive(controller.isActiveToolPinned());
		pinButton.addFastClickHandler(source -> {
			appW.closePopups();
			boolean pinned = !pinButton.isActive();
			controller.setActiveToolPinned(pinned);
			pinButton.setActive(pinned);
		});
		return pinButton;
	}

	private IconButton createSizeButton() {
		IconButton sizeButton =
				new IconButton(appW, null, getIcon(GeneralIcon.MEASUREMENT_SIZE), "Size");
		TestHarness.setAttr(sizeButton, "measurementSizeButton");
		AriaHelper.setAriaHasPopup(sizeButton);
		sizeButton.addFastClickHandler(source -> {
			if (sizePopup != null && sizePopup.isMenuShown()) {
				sizePopup.hideMenu();
				return;
			}
			appW.closePopups();
			sizePopup = createSizePopup(sizeButton);
			sizePopup.show(sizeButton, 0, styleBar.getOffsetHeight() + QuickStyleBar.POPUP_MENU_DISTANCE);
			appW.registerPopup(sizePopup.getPopupPanel());
			sizeButton.setActive(true);
			AriaHelper.setAriaExpanded(sizeButton, true);
		});
		return sizeButton;
	}

	private MeasurementToolSizePopup createSizePopup(IconButton sizeButton) {
		MeasurementToolSizePopup popup =
				new MeasurementToolSizePopup(appW, controller.getActiveToolSizeMode(), sizeMode -> {
					appW.closePopups();
					controller.setActiveToolSizeMode(sizeMode);
					onSizeModeChanged.run();
				});
		GPopupPanel popupPanel = popup.getPopupPanel();
		popupPanel.addAutoHidePartner(styleBar.getElement());
		popupPanel.addCloseHandler(event -> {
			sizeButton.deactivate();
			AriaHelper.setAriaExpanded(sizeButton, false);
		});
		return popup;
	}

	private IconSpec getIcon(GeneralIcon icon) {
		return appW.getGeneralIconResource().getImageResource(icon);
	}
}
