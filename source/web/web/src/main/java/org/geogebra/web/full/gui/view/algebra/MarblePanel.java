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

package org.geogebra.web.full.gui.view.algebra;

import org.geogebra.common.euclidian.event.PointerEventType;
import org.geogebra.web.full.css.MaterialDesignResources;
import org.geogebra.web.html5.gui.util.AriaHelper;
import org.geogebra.web.html5.gui.util.ClickStartHandler;
import org.geogebra.web.html5.gui.util.Dom;
import org.geogebra.web.html5.gui.view.button.StandardButton;
import org.geogebra.web.html5.util.DataTest;
import org.gwtproject.core.client.Scheduler;
import org.gwtproject.dom.client.BrowserEvents;
import org.gwtproject.event.dom.client.KeyDownEvent;
import org.gwtproject.event.dom.client.KeyDownHandler;
import org.gwtproject.user.client.DOM;
import org.gwtproject.user.client.ui.FlowPanel;

import elemental2.dom.KeyboardEvent;

/**
 * @author Zbynek
 */
public final class MarblePanel extends FlowPanel implements KeyDownHandler, AlgebraItemHeader {

	private final Marble marble;
	/** warning triangle / help button */
	private StandardButton btnWarning;
	/** plus button (new expression / text, ...) */
	StandardButton btnPlus;
	/** av item */
	RadioTreeItem item;
	/** plus menu */
	ContextMenuAVPlus cmPlus = null;

	/**
	 * @param item
	 *            AV item
	 * @param forInput whether this is for input row
	 */
	public MarblePanel(RadioTreeItem item, boolean forInput) {
		this.item = item;
		marble = new Marble(item);
		marble.setStyleName("marble");
		marble.setEnabled(shouldShowMarble());
		addStyleName("marblePanel");

		if (forInput) {
			addStyleName("plus");
			initPlus();
			return;
		}

		if (item.getGeo() != null) {
			marble.setChecked(item.geo.isEuclidianVisible());
			add(marble);
		} else {
			updateIcons(false);
		}
		update();
	}

	/**
	 * Update marble visibility and highlighting
	 */
	@Override
	public void update() {
		marble.setEnabled(shouldShowMarble());
		marble.setChecked(item.geo != null && item.geo.isEuclidianVisible());
	}

	private boolean shouldShowMarble() {
		return item.geo != null && item.geo.isEuclidianToggleable();
	}

	/**
	 * @param x
	 *            pointer x-coord
	 * @param y
	 *            pointer y-coord
	 * @return whether pointer is over this
	 */
	@Override
	public boolean isHit(double x, double y) {
		return x > getAbsoluteLeft()
				&& x < getAbsoluteLeft() + getOffsetWidth()
				&& y < getAbsoluteTop() + getOffsetHeight();
	}

	/**
	 * @param warning
	 *            whether warning triangle should be visible
	 */
	@Override
	public void updateIcons(boolean warning) {
		boolean textInput = item.getController().isInputAsText();
		if (textInput && !item.isInputTreeItem() && item.getController().isEditing()) {
			addStyleName("text");
		} else {
			removeStyleName("text");
		}

		clear();
		if (warning && !textInput) {
			initHelpToggle();
			add(btnWarning);
			addStyleName("error");
		} else if (item.geo == null) {
			initPlus();
			add(btnPlus);
			removeStyleName("error");
		} else {
			add(marble);
			marble.setEnabled(shouldShowMarble());
			removeStyleName("error");
		}
		AriaHelper.setLabel(marble, item.loc.getMenu("ShowHideObject"));
	}

	private void initHelpToggle() {
		if (btnWarning == null) {
			btnWarning = new StandardButton(MaterialDesignResources.INSTANCE.wrong_input(), 24);
			// when clicked, this steals focus
			// => we need to push focus to parent item
			Dom.addEventListener(btnWarning.getElement(), BrowserEvents.MOUSEOVER, event -> {
				item.setFocus(true);
				event.preventDefault();
				event.stopPropagation();
			});
		}
	}

	/**
	 * Create plus button if it doesn't exist, update the image
	 */
	public void initPlus() {
		if (btnPlus == null) {
			btnPlus = new StandardButton(MaterialDesignResources.INSTANCE.add_black(), 24);
			add(btnPlus);
			if (item.app.isUnbundled()) {
				btnPlus.addStyleName("flatButton");
			}

			ClickStartHandler.init(btnPlus, new ClickStartHandler(true, true) {

				@Override
				public void onClickStart(int x, int y, PointerEventType type) {
					item.preventBlur();
					onPlusPressed();
				}
			});
		}
		String tooltip = item.app.getLocalization().getMenu("AddItem");
		btnPlus.setTitle(tooltip);
		AriaHelper.setLabel(btnPlus, tooltip);
		btnPlus.setAltText(tooltip);
		AriaHelper.setHidden(btnPlus, true);
	}

	@Override
	public void setLabels() {
		if (cmPlus != null) {
			cmPlus.setLabels();
		}
	}

	/** Plus button handler */
	void onPlusPressed() {
		if (cmPlus == null) {
			cmPlus = new ContextMenuAVPlus(item);
		}
		item.cancelEditing();
		cmPlus.show(btnPlus, 16, 6);
	}

	@Override
	public void setTitle(String title) {
		AriaHelper.setTitle(this, title);
	}

	/**
	 * Shows the help panel
	 *
	 * @param item
	 *            item to show the help in
	 */
	public static void showDeferred(final RadioTreeItem item) {
		Scheduler.get().scheduleDeferred(() -> {
			item.setFocus(true);
			item.setShowInputHelpPanel(true);
			item.app.getGuiManager().getInputHelpPanel().focusCommand(item.getCommand());
		});
	}

	/**
	 * Check if item shows error.
	 *
	 * @param item
	 *            to check
	 *
	 * @return if there is an error or not.
	 */
	public static boolean checkError(final RadioTreeItem item) {
		item.preventBlur();
		item.requestFocus();
		return item.showCurrentError();
	}

	@Override
	public void onKeyDown(KeyDownEvent event) {
		Object source = event.getSource();
		KeyboardEvent keyEvent = event.getNativeEvent();
		if (source == btnPlus) {
			if (DOM.isEnterKey(keyEvent) || DOM.isSpaceKey(keyEvent)) {
				onPlusPressed();
			}
		}
	}

	@Override
	public void setIndex(int itemCount) {
		DataTest.MARBLE.applyWithIndex(marble, itemCount);
	}

	@Override
	public void setError(String errorMessage) {
		if (btnWarning != null) {
			btnWarning.setAltText(errorMessage);
			btnWarning.setTitle(errorMessage);
		}
	}
}
