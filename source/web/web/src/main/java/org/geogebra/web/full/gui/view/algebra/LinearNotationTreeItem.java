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

import org.geogebra.common.gui.AccessibilityGroup;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.gwtutil.NavigatorUtil;
import org.geogebra.web.full.gui.inputbar.AlgebraInputW;
import org.geogebra.web.html5.gui.inputfield.AutoCompleteTextFieldW;
import org.geogebra.web.html5.gui.util.AriaHelper;
import org.geogebra.web.html5.gui.util.FocusUtil;
import org.geogebra.web.html5.gui.zoompanel.FocusableWidget;
import org.gwtproject.core.client.Scheduler;
import org.gwtproject.event.dom.client.KeyDownEvent;
import org.gwtproject.event.dom.client.KeyDownHandler;
import org.gwtproject.user.client.DOM;
import org.gwtproject.user.client.ui.Label;
import org.gwtproject.user.client.ui.Widget;
import org.jspecify.annotations.Nullable;

public final class LinearNotationTreeItem extends RadioTreeItem implements KeyDownHandler {

	AutoCompleteTextFieldW textField;
	private @Nullable Label liveRegion;

	/**
	 * Creates an item for the input.
	 * @param kernel {@link Kernel}
	 * @param av {@link AlgebraViewW}
	 */
	public LinearNotationTreeItem(Kernel kernel, AlgebraViewW av) {
		super(kernel, av);
		ensureTextField();
	}

	/**
	 * Creates an item for an existing object.
	 * @param geo construction element
	 */
	public LinearNotationTreeItem(GeoElement geo) {
		super(geo);
		buildGui();
	}

	private void createTextField() {
		textField = new AutoCompleteTextFieldW(0, app, false, null);
		textField.setTabEnabled(false);
		textField.setAutoComplete(false);
		textField.setAutoCloseParentheses(false);
		updateInputText();
		textField.getTextField().addKeyDownHandler(this);
		textField.addInsertHandler(ignore -> updateInputText());
		textField.addFocusHandler(ignore -> {
			AriaHelper.setLabel(textField, null);
			getAV().startEditItem(geo);
		});
		textField.addBlurHandler(controller);
		FocusUtil.makeFocusable(textField.getElement());
		setDefaultAriaLabel();
		setupMobileLiveRegion();
	}

	private void setDefaultAriaLabel() {
		AriaHelper.setLabel(
				textField.getTextField(),
				geo != null ? null : app.getLocalization().getMenu("EnterExpression"));
	}

	private void updateInputText() {
		setText(getTextForEditing(false, StringTemplate.linearNotation));
	}

	private void setupMobileLiveRegion() {
		if (NavigatorUtil.isMobile() || NavigatorUtil.isMacOS()) {
			liveRegion = new Label();
			liveRegion.setStyleName("screenReaderStyle");
			AriaHelper.setRole(liveRegion, "status");
		}
	}

	private void setLiveRegionText(String text) {
		if (liveRegion != null) {
			liveRegion.setText(text);
		}
	}

	private void addTextField() {
		content.add(textField);
		if (liveRegion != null) {
			content.add(liveRegion);
		}
	}

	private void ensureTextField() {
		if (textField == null) {
			createTextField();
		}
	}

	@Override
	public void doUpdate() {
		ensureTextField();
		setNeedsUpdate(false);
		if (typeChanged()) {
			updateTreeItemAfterTypeChanged();
			return;
		}
		updateInputText();
		if (hasMarblePanel()) {
			marblePanel.update();
		}

		buildItemContent();
	}

	private void buildItemContent() {
		if (getController().isEditing() || geo == null) {
			return;
		}
		content.clear();
		if (shouldBuildItemWithTwoRows()) {
			buildItemWithTwoRows();
		} else {
			buildItemWithSingleRow();
		}
	}

	private void buildItemWithTwoRows() {
		createDVPanels();
		addTextField();
		if (updateOutputValuePanel()) {
			outputPanel.addValuePanel();
			content.add(outputPanel);
		}
	}

	private void buildItemWithSingleRow() {
		addTextField();
	}

	@Override
	public RadioTreeItem initInput() {
		insertHelpToggle();
		new FocusableWidget(AccessibilityGroup.ALGEBRA_ITEM, null, content) {
			@Override
			protected void focus(Widget widget) {
				setFocus(true);
			}

			@Override
			public boolean hasFocus() {
				return textField.hasFocus();
			}
		}.attachTo(app);
		getHelpToggle().setIndex(1);
		inputControl.addInputControls();

		content.clear();
		content.addStyleName("elemText");
		buildItemWithSingleRow();
		setItemWidth(getAV().getFullWidth());
		if (!content.isAttached()) {
			main.add(content);
		}
		return this;
	}

	@Override
	public boolean enterEditMode(boolean substituteNumbers) {
		boolean success = super.enterEditMode(substituteNumbers);
		content.removeStyleName("scrollableTextBox");
		return success;
	}

	@Override
	public boolean onEditStart() {
		updatePreview();
		adjustStyleBar();
		setFocus(true);
		getController().storeInitialInput();
		return true;
	}

	@Override
	public void onStopEdit() {
		cancelEditing();
	}

	@Override
	public void cancelEditing() {
		updateIcons(false);
		getController().setEditing(false);
		setFocus(false);

		showStyleBarIfNeeded();
		kernel.notifyUpdatePreviewFromInputBar(null, null);
		getAV().cancelEditItem();
		app.getActiveEuclidianView().requestFocus();
	}

	@Override
	public void setFocus(boolean focus) {
		ensureTextField();
		if (focus) {
			if (app.isUnbundled()) {
				app.hideMenu();
			}
			if (isInputTreeItem()) {
				MinMaxPanel.closeMinMaxPanel();
				getAV().restoreWidth(true);
			}
		} else if (isInputTreeItem()) {
			setItemWidth(getAV().getFullWidth());
		}
		if (geo == null) {
			initInput();
		}
		setFocusedStyle(focus, !app.getSelectionManager().hasPointerFocus());
		textField.setFocus(focus);
	}

	@Override
	public String getText() {
		return textField.getText();
	}

	@Override
	protected String getTextForEditing(boolean substituteNumbers, StringTemplate tpl) {
		if (geo == null) {
			return textField.getText();
		}
		return super.getTextForEditing(substituteNumbers, tpl);
	}

	@Override
	public void setText(String text) {
		textField.setText(text);
		setDefaultAriaLabel();
		setLiveRegionText("");
		if (getController().isEditing()) {
			updatePreview();
		}
	}

	@Override
	public void insertMath(String string) {
		if (textField != null) {
			textField.insertString(string);
		}
	}

	@Override
	public String getCommand() {
		return "";
	}

	@Override
	public boolean isLinearNotationItem() {
		return true;
	}

	@Override
	public void setItemWidth(int width) {
		textField.setWidth(width - 130);
		super.setItemWidth(width);
	}

	@Override
	protected void addDummyLabel() {
		// Not needed here
	}

	@Override
	public void onKeyDown(KeyDownEvent event) {
		getController().setEditing(true);
		if (DOM.isEnterKey(event.getNativeEvent())) {
			app.getAccessibilityManager().resetTabOverGeos();
			getController().onEnter(true);
			event.preventDefault();
			return;
		} else if (DOM.isTabKey(event.getNativeEvent())) {
			getController().onTab(event.getNativeEvent().shiftKey);
			event.preventDefault();
			return;
		} else if (DOM.isEscapeKey(event.getNativeEvent())) {
			getController().onEscape();
			event.preventDefault();
			return;
		}
		Scheduler.get().scheduleDeferred(this::updatePreview);
	}

	@Override
	protected void updatePreview() {
		kernel
				.getInputPreviewHelper()
				.updatePreviewFromInputBar(
						textField.getText(), geo, AlgebraInputW.getWarningHandler(this, app));
	}

	@Override
	protected void showPreview(GeoElement previewGeo) {
		String text = previewGeo.toValueString(StringTemplate.linearNotation);
		outputPanel.showPlainTextPreview(text);
		AriaHelper.setLabel(textField.getTextField(), "=" + text);
		setLiveRegionText("=" + text);
	}

	@Override
	public RadioTreeItem copy() {
		return new LinearNotationTreeItem(geo);
	}

	@Override
	public void insertString(String text) {
		textField.insertString(text);
	}

	@Override
	protected LinearNotationFocusAccess createFocusAccess() {
		return new LinearNotationFocusAccess(this);
	}

	@Override
	protected void rebuild() {
		unregisterCompositeFocus();
		createCompositeFocus(app.getAccessibilityManager());
		super.rebuild();
	}
}
