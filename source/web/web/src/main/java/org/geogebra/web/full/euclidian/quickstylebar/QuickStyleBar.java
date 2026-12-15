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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.geogebra.common.awt.GPoint;
import org.geogebra.common.euclidian.EuclidianConstants;
import org.geogebra.common.euclidian.EuclidianStyleBar;
import org.geogebra.common.euclidian.EuclidianView;
import org.geogebra.common.euclidian.measurement.MeasurementController;
import org.geogebra.common.gui.SetLabels;
import org.geogebra.common.gui.stylebar.StylebarPositioner;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoStickyNote;
import org.geogebra.common.kernel.geos.HasTextFormatter;
import org.geogebra.common.kernel.geos.TextProperties;
import org.geogebra.common.main.Localization;
import org.geogebra.common.main.undo.UndoActionObserver;
import org.geogebra.common.main.undo.UndoActionType;
import org.geogebra.common.properties.Property;
import org.geogebra.common.properties.PropertyResource;
import org.geogebra.common.properties.PropertySupplier;
import org.geogebra.common.properties.PropertyView;
import org.geogebra.common.properties.PropertyWrapper;
import org.geogebra.common.properties.aliases.BooleanProperty;
import org.geogebra.common.properties.factory.GeoElementPropertiesFactory;
import org.geogebra.common.properties.factory.PropertiesArray;
import org.geogebra.common.properties.impl.objects.TextStyleProperty;
import org.geogebra.web.full.euclidian.quickstylebar.components.IconButtonWithProperty;
import org.geogebra.web.full.euclidian.quickstylebar.components.InlineComboBox;
import org.geogebra.web.full.euclidian.quickstylebar.icon.PropertiesIconResource;
import org.geogebra.web.full.gui.ContextMenuGeoElementW;
import org.geogebra.web.full.gui.GuiManagerW;
import org.geogebra.web.full.gui.toolbar.mow.toolbox.components.IconButton;
import org.geogebra.web.full.javax.swing.GPopupMenuW;
import org.geogebra.web.full.main.AppWFull;
import org.geogebra.web.html5.euclidian.FontLoader;
import org.geogebra.web.html5.gui.BaseWidgetFactory;
import org.geogebra.web.html5.gui.GPopupPanel;
import org.geogebra.web.html5.gui.util.ClickStartHandler;
import org.geogebra.web.html5.main.AppW;
import org.geogebra.web.html5.main.general.GeneralIcon;
import org.geogebra.web.html5.util.EventUtil;
import org.geogebra.web.html5.util.TestHarness;
import org.gwtproject.dom.client.BrowserEvents;
import org.gwtproject.dom.style.shared.Unit;
import org.gwtproject.user.client.ui.FlowPanel;
import org.jspecify.annotations.Nullable;

import com.google.gwt.core.client.Scheduler;

import elemental2.dom.Event;

/**
 * Quick style bar containing IconButtons with dynamic position
 */
public class QuickStyleBar extends FlowPanel implements EuclidianStyleBar {
	private final EuclidianView ev;
	private final StylebarPositioner stylebarPositioner;
	private final List<IconButton> quickButtons = new ArrayList<>();
	private final List<InlineComboBox> fontSizeBoxes = new ArrayList<>();
	public static final int POPUP_MENU_DISTANCE = 8;
	private final PropertyWrapper propertyWrapper;
	private @Nullable ContextMenuGeoElementW contextMenu;
	GeoElementPropertiesFactory geoElementPropertiesFactory;
	private final PropertiesIconResource propertiesIconResource;
	private boolean focusFontSizeBoxAfterUpdateRequested;
	private int comboBoxCaretPositionAfterUpdate = -1;
	private @Nullable MeasurementToolStyleBarButtons measurementToolButtons;

	/**
	 * @param ev - parent view
	 */
	public QuickStyleBar(EuclidianView ev, AppWFull app) {
		this.ev = ev;
		this.stylebarPositioner = new StylebarPositioner(ev.getApplication());
		this.propertyWrapper = new PropertyWrapper(ev.getApplication());
		geoElementPropertiesFactory = app.getGeoElementPropertiesFactory();
		propertiesIconResource = app.getPropertiesIconResource();
		addStyleName("quickStylebar");
		addHandlers();
		buildGUI();
		TestHarness.setAttr(this, "dynamicStyleBar");
		// does not do anything if webfont path is empty
		FontLoader.loadAllBundled(app.getAppletParameters().getParamWebfontsUrl());
	}

	private void buildGUI() {
		measurementToolButtons = null;
		List<GeoElement> activeGeoList = stylebarPositioner.createActiveGeoList();
		if (activeGeoList.isEmpty()) {
			return;
		}
		MeasurementController measurementController =
				ev.getEuclidianController().getMeasurementController();
		if (activeGeoList.size() == 1
				&& measurementController.isToolImageWithSizeModes(activeGeoList.get(0))) {
			addMeasurementToolButtons(measurementController);
			return;
		}
		Localization localization = getApp().getLocalization();

		Property imageOpacityProperty =
				geoElementPropertiesFactory.createImageOpacityProperty(localization, activeGeoList);
		addPropertyPopupButton(activeGeoList, null, false, imageOpacityProperty);

		addCropButton();

		PropertiesArray colorWithOpacityProperty =
				geoElementPropertiesFactory.createNotesColorWithOpacityProperties(
						localization, activeGeoList);
		addColorPropertyButton(
				activeGeoList, UndoActionType.STYLE, colorWithOpacityProperty.getProperties());

		PropertySupplier colorProperty = propertyWrapper.withStrokeSplitting(
				(geos) -> geoElementPropertiesFactory.createObjectColorProperty(localization, geos),
				activeGeoList);
		addColorPropertyButton(activeGeoList, UndoActionType.STYLE, colorProperty);

		Property textBackgroundColorProperty =
				geoElementPropertiesFactory.createTextBackgroundColorProperty(localization, activeGeoList);
		addColorPropertyButton(
				activeGeoList, UndoActionType.STYLE_OR_TABLE_CONTENT, textBackgroundColorProperty);

		PropertiesArray pointStyleProperty =
				geoElementPropertiesFactory.createPointStyleExtendedProperties(localization, activeGeoList);
		addPropertyPopupButton(activeGeoList, "pointStyle", true, pointStyleProperty.getProperties());

		if (getApp().isWhiteboardActive()) {
			Property fillingStyleProperty =
					geoElementPropertiesFactory.createFillingStyleProperty(localization, activeGeoList);
			addPropertyPopupButton(activeGeoList, null, false, fillingStyleProperty);
		}

		List<PropertySupplier> lineStylePropertyWithSplit = new ArrayList<>();
		lineStylePropertyWithSplit.add(propertyWrapper.withStrokeSplitting(
				geos -> geoElementPropertiesFactory.createLineStyleProperty(localization, geos),
				activeGeoList));
		lineStylePropertyWithSplit.add(propertyWrapper.withStrokeSplitting(
				geos -> geoElementPropertiesFactory.createThicknessProperty(localization, geos),
				activeGeoList));

		addPropertyPopupButton(
				activeGeoList,
				null,
				false,
				lineStylePropertyWithSplit.stream()
						.filter(Objects::nonNull)
						.toArray(PropertySupplier[]::new));

		Property segmentStartProperty =
				geoElementPropertiesFactory.createSegmentStartProperty(localization, activeGeoList);
		addPropertyPopupButton(activeGeoList, "segmentStyle", true, segmentStartProperty);

		Property segmentEndProperty =
				geoElementPropertiesFactory.createSegmentEndProperty(localization, activeGeoList);
		addPropertyPopupButton(activeGeoList, "segmentStyle", true, segmentEndProperty);

		PropertiesArray cellBorderProperty =
				geoElementPropertiesFactory.createCellBorderStyleProperties(localization, activeGeoList);
		addPropertyPopupButton(
				activeGeoList,
				"cellBorderStyle",
				true,
				UndoActionType.STYLE_OR_TABLE_CONTENT,
				cellBorderProperty.getProperties());

		PropertiesArray objectBorderProperty =
				geoElementPropertiesFactory.createObjectBorderProperties(localization, activeGeoList);
		addColorPropertyButton(
				activeGeoList, UndoActionType.STYLE, objectBorderProperty.getProperties());

		addDivider();

		Property fontProperty =
				geoElementPropertiesFactory.createFontProperty(localization, activeGeoList);
		addFontPropertyButton(activeGeoList, fontProperty);

		addDivider();

		boolean isWhiteboardActive = getApp().isWhiteboardActive();

		Property fontSizeProperty =
				geoElementPropertiesFactory.createTextFontSizeProperty(localization, activeGeoList);

		if (isWhiteboardActive) {
			addFontSizeComboBox(activeGeoList, fontSizeProperty);
			addDivider();
		}

		Property fontColorProperty =
				geoElementPropertiesFactory.createTextFontColorProperty(localization, activeGeoList);
		addColorPropertyButton(activeGeoList, UndoActionType.STYLE_OR_CONTENT, fontColorProperty);

		if (!isWhiteboardActive) {
			addPropertyPopupButton(
					activeGeoList,
					"gwt-PopupPanel contextSubMenu",
					true,
					UndoActionType.STYLE_OR_CONTENT,
					fontSizeProperty);
		}

		PropertiesArray fontStyleProperty =
				geoElementPropertiesFactory.createFontStyleProperties(localization, activeGeoList);
		addColorPropertyButton(
				activeGeoList,
				UndoActionType.STYLE_OR_CONTENT,
				"fontStyle",
				fontStyleProperty.getProperties());

		if (isWhiteboardActive) {
			TextStyleProperty inlineTextStyles =
					geoElementPropertiesFactory.createTextStyleProperties(localization, activeGeoList);
			if (inlineTextStyles != null) {
				addPropertyPopupButton(
						activeGeoList,
						UndoActionType.STYLE_OR_CONTENT,
						inlineTextStyles.getIcon(),
						inlineTextStyles.getName(),
						inlineTextStyles.getProperties());
			}
		} else {
			BooleanProperty boldProperty =
					geoElementPropertiesFactory.createBoldProperty(localization, activeGeoList);
			addTextFormatPropertyButton(activeGeoList, boldProperty);

			BooleanProperty italicProperty =
					geoElementPropertiesFactory.createItalicProperty(localization, activeGeoList);
			addTextFormatPropertyButton(activeGeoList, italicProperty);

			BooleanProperty underlineProperty =
					geoElementPropertiesFactory.createUnderlineProperty(localization, activeGeoList);
			addTextFormatPropertyButton(activeGeoList, underlineProperty);
		}
		PropertySupplier[] properties =
				SpecialSymbolProperty.forGeos(ev.getApplication().getLocalization(), activeGeoList);
		if (properties.length > 0) {
			addPropertyPopupButton(
					activeGeoList, "symbolPopup", true, UndoActionType.STYLE_OR_CONTENT, properties);
		}

		Property horizontalAlignmentProperty =
				geoElementPropertiesFactory.createHorizontalAlignmentProperty(localization, activeGeoList);
		addPropertyPopupButton(
				activeGeoList, null, true, UndoActionType.STYLE_OR_CONTENT, horizontalAlignmentProperty);

		Property verticalAlignmentProperty =
				geoElementPropertiesFactory.createVerticalAlignmentProperty(localization, activeGeoList);
		addPropertyPopupButton(
				activeGeoList,
				null,
				true,
				UndoActionType.STYLE_OR_TABLE_CONTENT,
				verticalAlignmentProperty);

		if (!isWhiteboardActive) {
			PropertiesArray labelProperties =
					geoElementPropertiesFactory.createLabelProperties(localization, activeGeoList);
			addPropertyPopupButton(activeGeoList, "labelStyle", true, labelProperties.getProperties());
		}

		addDivider();

		addDeleteButton();
		addContextMenuButton();
	}

	private void addMeasurementToolButtons(MeasurementController measurementController) {
		MeasurementToolStyleBarButtons buttons = new MeasurementToolStyleBarButtons(
				getApp(), measurementController, this, this::updateStyleBar);
		buttons.createButtons().forEach(this::styleAndRegisterButton);
		measurementToolButtons = buttons;
	}

	private void addFontPropertyButton(List<GeoElement> geos, Property fontProperty) {
		if (fontProperty == null) {
			return;
		}
		propertyWrapper.addActionObservers(
				new PropertySupplier[] {fontProperty}, geos, UndoActionType.STYLE_OR_CONTENT);
		IconButton button = new IconButtonWithProperty(
				getApp(),
				"gwt-PopupPanel contextSubMenu",
				propertiesIconResource.getImageResource(fontProperty),
				fontProperty.getName(),
				geos,
				true,
				fontProperty);
		button.addStyleName("fontButton");
		styleAndRegisterButton(button);
	}

	private void addFontSizeComboBox(List<GeoElement> geos, Property fontSizeProperty) {
		if (fontSizeProperty == null) {
			return;
		}
		PropertyView propertyView = PropertyView.of(fontSizeProperty);
		if (!(propertyView instanceof PropertyView.ComboBox comboBox)) {
			return;
		}
		propertyWrapper.addActionObservers(
				new PropertySupplier[] {fontSizeProperty}, geos, UndoActionType.STYLE_OR_CONTENT);

		InlineComboBox fontSizeBox = new InlineComboBox(
				getApp(),
				comboBox,
				this::requestFontSizeBoxFocusAfterUpdate,
				"FontSize",
				() -> geos.stream()
								.allMatch(geo -> geo instanceof GeoStickyNote note && note.isAutoFontSize())
						? "Automatic"
						: "FontSize");
		fontSizeBox.addPopupClassName("quickStyleBarFontSizePopup");
		fontSizeBox.addStyleName("quickStyleBarFontSizeBox");
		fontSizeBoxes.add(fontSizeBox);
		add(fontSizeBox);
	}

	private void addColorPropertyButton(
			List<GeoElement> geos, UndoActionType undoFiler, PropertySupplier... properties) {
		addColorPropertyButton(geos, undoFiler, "", properties);
	}

	private void addColorPropertyButton(
			List<GeoElement> geos,
			UndoActionType undoFiler,
			String className,
			PropertySupplier... properties) {
		if (properties.length == 0 || properties[0] == null || properties[0].get() == null) {
			return;
		}
		Property firstProperty = properties[0].get();
		propertyWrapper.addActionObservers(properties, geos, undoFiler);
		IconButtonWithProperty colorButton = new IconButtonWithProperty(
				getApp(),
				className.isEmpty() ? "colorStyle" : "colorStyle " + className,
				propertiesIconResource.getImageResource(firstProperty),
				firstProperty.getName(),
				geos,
				true,
				properties);

		setPopupHandlerWithUndoAction(colorButton);
		styleAndRegisterButton(colorButton);
	}

	private void addTextFormatPropertyButton(List<GeoElement> geos, BooleanProperty property) {
		if (property == null
				|| !(geos.get(0) instanceof HasTextFormatter || geos.get(0) instanceof TextProperties)) {
			return;
		}
		property.addValueObserver(new UndoActionObserver(geos, UndoActionType.STYLE_OR_CONTENT));
		IconButton toggleButton = new IconButton(
				getApp(), null, propertiesIconResource.getImageResource(property), property.getName());
		toggleButton.setActive(property.getValue());
		addFastClickHandlerWithUndoContentAction(toggleButton, property);
		styleAndRegisterButton(toggleButton);
	}

	protected void addFastClickHandlerWithUndoContentAction(
			IconButton btn, BooleanProperty property) {
		btn.addFastClickHandler(ignore -> {
			getApp().closePopups();
			property.setValue(!btn.isActive());
			btn.setActive(!btn.isActive());
		});
	}

	protected void setPopupHandlerWithUndoAction(IconButtonWithProperty iconButton) {
		iconButton.addPopupHandler((property, value) -> {
			getApp().closePopups();
			property.setValue(value);
		});
	}

	private void addPropertyPopupButton(
			List<GeoElement> geos,
			String className,
			boolean closePopupOnAction,
			PropertySupplier... properties) {
		addPropertyPopupButton(geos, className, closePopupOnAction, UndoActionType.STYLE, properties);
	}

	private void addPropertyPopupButton(
			List<GeoElement> geos,
			String className,
			boolean closePopupOnAction,
			UndoActionType undoType,
			PropertySupplier... properties) {
		if (properties.length == 0 || properties[0] == null || properties[0].get() == null) {
			return;
		}
		Property firstProperty = properties[0].get();
		propertyWrapper.addActionObservers(properties, geos, undoType);
		IconButton button = new IconButtonWithProperty(
				getApp(),
				className,
				propertiesIconResource.getImageResource(firstProperty),
				firstProperty.getName(),
				geos,
				closePopupOnAction,
				properties);
		styleAndRegisterButton(button);
	}

	private void addPropertyPopupButton(
			List<GeoElement> geos,
			UndoActionType undoType,
			PropertyResource icon,
			String ariaLabel,
			PropertySupplier... properties) {
		if (properties.length == 0 || properties[0] == null || properties[0].get() == null) {
			return;
		}
		propertyWrapper.addActionObservers(properties, geos, undoType);
		IconButton button = new IconButtonWithProperty(
				getApp(),
				null,
				propertiesIconResource.getImageResource(icon),
				ariaLabel,
				geos,
				true,
				properties);
		styleAndRegisterButton(button);
	}

	private void addDivider() {
		if (getElement().hasChildNodes() && !isLastElemDivider()) {
			add(BaseWidgetFactory.INSTANCE.newDivider(true));
		}
	}

	private boolean isLastElemDivider() {
		String lastElemClassName =
				getChildren() != null ? getChildren().get(getChildren().size() - 1).getStyleName() : "";
		return lastElemClassName.contains("divider");
	}

	private void addDeleteButton() {
		IconButton deleteButton = new IconButton(
				getApp(),
				() -> {
					getApp().closePopups();
					getApp().splitAndDeleteSelectedObjects();
					setVisible(false);
				},
				getApp().getGeneralIconResource().getImageResource(GeneralIcon.DELETE),
				"Delete");
		styleAndRegisterButton(deleteButton);
	}

	private void addCropButton() {
		if (!(isImageGeoSelected()
				&& getApp().isWhiteboardActive()
				&& ev.getMode() != EuclidianConstants.MODE_SELECT)) {
			return;
		}

		IconButton cropButton = new IconButton(
				getApp(),
				null,
				getApp().getGeneralIconResource().getImageResource(GeneralIcon.CROP),
				"stylebar.Crop");
		cropButton.setActive(ev.getBoundingBox() != null && ev.getBoundingBox().isCropBox());
		cropButton.addFastClickHandler((source) -> {
			getApp().closePopups();
			cropButton.setActive(!cropButton.isActive());
			ev.getEuclidianController().updateBoundingBoxFromSelection(cropButton.isActive());
			ev.repaintView();
		});
		styleAndRegisterButton(cropButton);
	}

	private void addContextMenuButton() {
		IconButton contextMenuBtn = new IconButton(
				getApp(),
				null,
				getApp().getGeneralIconResource().getImageResource(GeneralIcon.MORE),
				"More");

		contextMenuBtn.addFastClickHandler((event) -> {
			contextMenu = createContextMenu(contextMenuBtn);
			getApp().closePopups();
			GPopupMenuW popupMenu = contextMenu.getWrappedPopup();
			if (popupMenu.isMenuShown()) {
				popupMenu.hideMenu();
			} else {
				popupMenu.show(contextMenuBtn, 0, getOffsetHeight() + POPUP_MENU_DISTANCE);
				getApp().registerPopup(popupMenu.getPopupPanel());
			}

			contextMenuBtn.setActive(popupMenu.isMenuShown());
			getApp().hideKeyboard();
		});

		styleAndRegisterButton(contextMenuBtn);
	}

	private ContextMenuGeoElementW createContextMenu(IconButton contextMenuBtn) {
		ContextMenuGeoElementW contextMenu = ((GuiManagerW) getApp().getGuiManager())
				.getPopupMenu(ev.getEuclidianController().getAppSelectedGeos());
		GPopupPanel popupPanel = contextMenu.getWrappedPopup().getPopupPanel();
		popupPanel.addAutoHidePartner(getElement());
		popupPanel.addCloseHandler(closeEvent -> {
			contextMenuBtn.deactivate();
			contextMenu.getWrappedPopup().hideMenu();
		});

		return contextMenu;
	}

	private void styleAndRegisterButton(IconButton button) {
		button.addStyleName("small");
		quickButtons.add(button);
		add(button);
	}

	private AppW getApp() {
		return (AppW) ev.getApplication();
	}

	private void addHandlers() {
		ev.getApplication().getSelectionManager().addSelectionListener((geo, addToSelection) -> {
			if (addToSelection) {
				return;
			}
			updateStyleBar();
		});
		// stop propagation of start/end events for pointer types so that they're not killed in EV
		EventUtil.stopPointer(getElement());
		ClickStartHandler.initDefaults(asWidget(), false, true);
		// with Apple Pen specifically, this needs to be done for touchmove as well
		getApp()
				.getGlobalHandlers()
				.addEventListener(getElement(), BrowserEvents.TOUCHMOVE, Event::stopPropagation);
	}

	@Override
	public void setMode(int mode) {
		// nothing for now
	}

	@Override
	public void setLabels() {
		quickButtons.forEach(SetLabels::setLabels);
		fontSizeBoxes.forEach(SetLabels::setLabels);
		if (contextMenu != null) {
			contextMenu.update();
		}
	}

	@Override
	public void restoreDefaultGeo() {
		// nothing for now
	}

	@Override
	public void updateStyleBar() {
		if (!isVisible()) {
			return;
		}

		clear();
		fontSizeBoxes.clear();
		buildGUI();
		// update from slider may trigger temporarily removing geos; use deferred here to
		// avoid closing of the StyleBar
		Scheduler.get().scheduleDeferred(() -> {
			GPoint position =
					stylebarPositioner.getPositionForStyleBar(getOffsetWidth(), getOffsetHeight());
			if (position != null) {
				getElement().getStyle().setLeft(position.x, Unit.PX);
				getElement().getStyle().setTop(position.y, Unit.PX);
				focusFontSizeBoxAfterUpdateIfNeeded();
			} else {
				setVisible(false);
				closeQuickStyleBarPopups();
			}
		});
	}

	@Override
	public void updateFontSize() {
		fontSizeBoxes.forEach(InlineComboBox::updateValue);
	}

	@Override
	public void updateButtonPointCapture(int mode) {
		// nothing for now
	}

	@Override
	public void updateVisualStyle(GeoElement geo) {
		if (!isVisible()) {
			return;
		}

		closeQuickStyleBarPopups();
		updateStyleBar();
	}

	@Override
	public int getPointCaptureSelectedIndex() {
		return 0;
	}

	@Override
	public void updateGUI() {
		// nothing for now
	}

	@Override
	public void hidePopups() {
		// nothing for now
	}

	@Override
	public void resetFirstPaint() {
		// nothing for now
	}

	@Override
	public void reinit() {
		// nothing for now
	}

	private boolean isImageGeoSelected() {
		return ev.getEuclidianController().getAppSelectedGeos().size() == 1
				&& ev.getEuclidianController().getAppSelectedGeos().get(0).isGeoImage();
	}

	private void closeQuickStyleBarPopups() {
		for (IconButton button : quickButtons) {
			if (button instanceof IconButtonWithProperty) {
				((IconButtonWithProperty) button).closePopup();
			}
		}
		fontSizeBoxes.forEach(InlineComboBox::closePopup);
		if (measurementToolButtons != null) {
			measurementToolButtons.closePopup();
		}
	}

	private void requestFontSizeBoxFocusAfterUpdate(int caretPos) {
		focusFontSizeBoxAfterUpdateRequested = true;
		comboBoxCaretPositionAfterUpdate = caretPos;
	}

	private void focusFontSizeBoxAfterUpdateIfNeeded() {
		if (!focusFontSizeBoxAfterUpdateRequested) {
			return;
		}
		focusFontSizeBoxAfterUpdateRequested = false;
		if (!fontSizeBoxes.isEmpty()) {
			fontSizeBoxes.get(0).focusWithoutPopup(comboBoxCaretPositionAfterUpdate);
		}
	}
}
