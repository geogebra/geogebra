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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map.Entry;

import org.geogebra.common.euclidian.ScreenReaderAdapter;
import org.geogebra.common.gui.AccessibilityGroup;
import org.geogebra.common.gui.view.algebra.AlgebraItem;
import org.geogebra.common.gui.view.algebra.AlgebraView;
import org.geogebra.common.gui.view.algebra.GeoSelectionCallback;
import org.geogebra.common.io.XMLStringBuilder;
import org.geogebra.common.io.layout.DockPanelData;
import org.geogebra.common.io.layout.PerspectiveDecoder;
import org.geogebra.common.javax.swing.SwingConstants;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.LayerView;
import org.geogebra.common.kernel.ModeSetter;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.algos.AlgoCurveCartesian;
import org.geogebra.common.kernel.algos.AlgoDependentText;
import org.geogebra.common.kernel.geos.GProperty;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoNumeric;
import org.geogebra.common.kernel.geos.GeoText;
import org.geogebra.common.main.App;
import org.geogebra.common.main.App.InputPosition;
import org.geogebra.common.main.Localization;
import org.geogebra.common.main.MyError.Errors;
import org.geogebra.common.main.settings.AlgebraSettings;
import org.geogebra.common.main.settings.SettingListener;
import org.geogebra.common.ownership.GlobalScope;
import org.geogebra.common.ownership.SuiteScope;
import org.geogebra.common.plugin.EventType;
import org.geogebra.common.util.debug.GeoGebraProfiler;
import org.geogebra.common.util.debug.Log;
import org.geogebra.editor.share.event.KeyEvent;
import org.geogebra.editor.share.util.GWTKeycodes;
import org.geogebra.web.full.gui.GuiManagerW;
import org.geogebra.web.full.gui.layout.DockSplitPaneW;
import org.geogebra.web.full.gui.layout.panels.AlgebraPanelInterface;
import org.geogebra.web.full.gui.layout.panels.AlgebraStyleBarW;
import org.geogebra.web.html5.Browser;
import org.geogebra.web.html5.awt.PrintableW;
import org.geogebra.web.html5.euclidian.EuclidianViewW;
import org.geogebra.web.html5.euclidian.ReaderWidget;
import org.geogebra.web.html5.gui.HasThumbnailURL;
import org.geogebra.web.html5.gui.util.AriaHelper;
import org.geogebra.web.html5.gui.util.CancelEventTimer;
import org.geogebra.web.html5.gui.util.Dom;
import org.geogebra.web.html5.gui.util.FocusUtil;
import org.geogebra.web.html5.main.AppW;
import org.geogebra.web.html5.main.DrawEquationW;
import org.geogebra.web.html5.main.GlobalKeyDispatcherW;
import org.geogebra.web.html5.main.TimerSystemW;
import org.geogebra.web.html5.util.CopyPasteW;
import org.geogebra.web.shared.SharedResources;
import org.gwtproject.animation.client.AnimationScheduler;
import org.gwtproject.animation.client.AnimationScheduler.AnimationCallback;
import org.gwtproject.core.client.Scheduler;
import org.gwtproject.dom.client.BrowserEvents;
import org.gwtproject.dom.client.Element;
import org.gwtproject.dom.client.Node;
import org.gwtproject.dom.style.shared.Unit;
import org.gwtproject.event.dom.client.MouseDownEvent;
import org.gwtproject.event.dom.client.MouseMoveEvent;
import org.gwtproject.event.dom.client.TouchEndEvent;
import org.gwtproject.event.dom.client.TouchMoveEvent;
import org.gwtproject.event.dom.client.TouchStartEvent;
import org.gwtproject.event.logical.shared.OpenEvent;
import org.gwtproject.event.logical.shared.OpenHandler;
import org.gwtproject.user.client.DOM;
import org.gwtproject.user.client.ui.FlowPanel;
import org.gwtproject.user.client.ui.HasTreeItems;
import org.gwtproject.user.client.ui.InlineLabel;
import org.gwtproject.user.client.ui.ProvidesResize;
import org.gwtproject.user.client.ui.Tree;
import org.gwtproject.user.client.ui.TreeItem;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import elemental2.dom.CanvasRenderingContext2D;
import elemental2.dom.DomGlobal;
import elemental2.dom.Event;
import elemental2.dom.HTMLCanvasElement;
import elemental2.dom.KeyboardEvent;
import jsinterop.base.Js;

/**
 * HTML5 version of AV
 *
 */
public final class AlgebraViewW extends Tree
		implements LayerView,
				AlgebraView,
				OpenHandler<TreeItem>,
				SettingListener<AlgebraSettings>,
				ProvidesResize,
				PrintableW,
				HasThumbnailURL {

	private static final int THUMBNAIL_SIZE = 256;
	private static final double THUMBNAIL_SCALE = .75;
	/** app */
	private final AppW app;
	/** Localization */
	private final Localization loc;
	/** Kernel */
	private final Kernel kernel;

	private final AnimationScheduler repaintScheduler = AnimationScheduler.get();
	/** Input item */
	private @Nullable RadioTreeItem inputPanelLatex;

	private AlgebraStyleBarW styleBar;
	private boolean editItem = false;
	private GeoElement draggedGeo;
	private int mqFontSize = -1;
	private int maxItemWidth = 0;
	private boolean latexLoaded;
	private int userWidth;
	private TreeItem inputPanelTreeItem;
	private boolean isShowingAuxiliaryObjects;
	/** whether it's attached to kernel */
	private boolean attached = false;

	private final AnimationCallback repaintCallback = ts -> doRepaint();

	private final AnimationCallback repaintSlidersCallback = ts -> doRepaintSliders();
	private final GeoSelectionCallback selectionCallback = new GeoSelectionCallback();
	/**
	 * The mode of the tree, see MODE_DEPENDENCY, MODE_TYPE
	 */
	private SortMode treeMode = SortMode.ORDER;

	private boolean showAuxiliaryObjectsSettings = false;

	private boolean settingsChanged = false;

	/**
	 * Nodes for tree mode MODE_DEPENDENCY
	 */
	private TreeItem depNode;

	private TreeItem indNode;
	private TreeItem auxiliaryNode;

	/**
	 * Root node for tree mode MODE_TYPE.
	 */
	private TreeItem rootType;

	/**
	 * Nodes for tree mode MODE_TYPE
	 */
	private HashMap<String, TreeItem> typeNodesMap;

	/* for SortMode.ORDER */
	private TreeItem rootOrder;

	/* for SortMode.LAYER */
	private TreeItem rootLayer;
	private HashMap<Integer, TreeItem> layerNodesMap;

	private final HashMap<GeoElement, RadioTreeItem> nodeTable = new HashMap<>(500);

	private int waitForRepaint = TimerSystemW.SLEEPING_FLAG;

	private RadioTreeItem activeItem;

	private final AVSelectionController selectionCtrl;
	private final ItemFactory itemFactory;
	private final List<GeoElement> addOnRepaint = new ArrayList<>();
	private boolean scrollOnRepaint;
	private final ReaderWidget readerWidget;
	private boolean allowScreenReaderForInput;
	private boolean batchAdditions;

	/**
	 * Creates new AV
	 *
	 * @param algCtrl
	 *            controller
	 */
	public AlgebraViewW(AlgebraControllerW algCtrl) {
		super(new TreeImages());
		Log.debug("creating Algebra View");
		this.app = (AppW) algCtrl.getApplication();
		this.loc = app.getLocalization();
		this.kernel = app.getKernel();
		this.itemFactory = new ItemFactory();
		this.addOpenHandler(this);
		selectionCtrl = new AVSelectionController(app);
		algCtrl.setView(this);
		initGUI(algCtrl);
		SuiteScope suiteScope = GlobalScope.getSuiteScope(app);
		if (suiteScope != null) {
			suiteScope.restrictionsController.registerRestrictable(selectionCallback);
		}
		app.getSelectionManager().addSelectionListener((geo, addToSelection) -> updateSelection());
		app.getGgbApi().setEditor(new AlgebraMathEditorAPI(this));
		readerWidget = new ReaderWidget("A", () -> FocusUtil.focusNoScroll(getElement()));
		EuclidianViewW.attachReaderWidget(readerWidget, app);
	}

	private void initGUI(AlgebraControllerW algCtrl) {
		// add listener
		addDomHandler(algCtrl, MouseDownEvent.getType());
		addDomHandler(algCtrl, MouseMoveEvent.getType());
		addBitlessDomHandler(algCtrl, TouchStartEvent.getType());
		addBitlessDomHandler(algCtrl, TouchEndEvent.getType());
		addBitlessDomHandler(algCtrl, TouchMoveEvent.getType());

		// initializes the tree model, important to set tree mode first to avoid
		// inf. loop #3651
		treeMode = getSettings().getTreeMode();
		initModel();

		setLabels();

		getElement().addClassName("algebraView");

		// needed to have tabindex >= 0 with focus to catch keyboard events
		getElement().setTabIndex(0);
		GlobalKeyDispatcherW keyDispatcher = this.app.getGlobalKeyDispatcher();
		addKeyDownHandler(keyDispatcher);
		addKeyUpHandler(keyDispatcher);
		addKeyPressHandler(keyDispatcher);
		Node focusable = getElement().getChild(0);
		if (focusable instanceof Element focusableElement) {
			handleKeyPress(focusableElement, keyDispatcher);
		}
		handleKeyPress(getElement(), keyDispatcher);
		if (!app.getAppletParameters().preventFocus()) {
			setFocus(true);
		}

		// Initialize settings and register listener
		getSettings().addListener(this);
		settingsChanged(getSettings());
	}

	private void handleKeyPress(Element focusableElement, GlobalKeyDispatcherW keyDispatcher) {
		Dom.addEventListener(focusableElement, BrowserEvents.KEYPRESS, evt -> {
			if (!CopyPasteW.incorrectTarget(evt.target)) {
				keyDispatcher.onKeyPressNative(Js.uncheckedCast(evt));
			}
		});
	}

	@Override
	public void setFocus(boolean focus) {
		if (focus) {
			focusAfterRead();
		} else {
			getElement().blur();
		}
	}

	@Override
	public void onBrowserEvent(Event event) {
		// as arrow keys are prevented in super.onBrowserEvent,
		// we need to handle arrow key events before that
		String eventType = event.type;
		boolean activeCompositeFocus = hasActiveCompositeFocus();
		switch (eventType) {
			default:
				// do nothing
				break;
			case BrowserEvents.KEYUP:
				if (Js.<KeyboardEvent>uncheckedCast(event).code.startsWith("Arrow")) {
					// this may be enough for Safari too, because it is not
					// onkeypress
					if (!(editItem || Browser.isTabletBrowser()) && !activeCompositeFocus) {
						dispatchToGeosAndKill(Js.uncheckedCast(event));
						return;
					}
				}
				break;
			case BrowserEvents.KEYDOWN:
				// put this on keydown to prevent focus jump when entering to composite (win)
				if (Js.<KeyboardEvent>uncheckedCast(event).code.startsWith("Arrow")) {
					if (activeCompositeFocus) {
						dispatchToGeosAndKill(Js.uncheckedCast(event));
						return;
					}
				}
				break;
			case BrowserEvents.MOUSEDOWN:
			case BrowserEvents.TOUCHSTART:
				app.closePopups();
		}

		if (Browser.isTabletBrowser()) {
			handleTabletKeyboard(event);
			return;
		}
		if (!editItem) {
			// background click
			if (eventType.equals("click")
					&& !CancelEventTimer.cancelKeyboardHide()
					&& !CancelEventTimer.cancelMouseEvent()) {
				app.hideKeyboard();
			}
			propagateEvent(event, eventType);
		}
	}

	private void propagateEvent(Event event, String eventType) {
		if (eventType.startsWith("key")) {
			KeyboardEvent keyEvent = Js.uncheckedCast(event);
			if (keyEvent.code.startsWith("Arrow")) {
				keyEvent.stopPropagation();
				keyEvent.preventDefault();
			}
		} else {
			super.onBrowserEvent(Js.uncheckedCast(event));
		}
	}

	private void dispatchToGeosAndKill(KeyboardEvent event) {
		app.getGlobalKeyDispatcher().handleSelectedGeosKeys(event);
		event.stopPropagation();
		event.preventDefault();
	}

	private boolean hasActiveCompositeFocus() {
		List<GeoElement> geos = selectionCtrl.getSelectedGeos();
		if (geos.size() == 1) {
			RadioTreeItem ri = nodeTable.get(geos.get(0));
			return ri != null && ri.hasActiveCompositeFocus();
		}
		return false;
	}

	/**
	 * handles input of keyboard attached to tablet
	 *
	 * @param event
	 *            keyboard events
	 */
	private void handleTabletKeyboard(Event event) {
		switch (event.type) {
			case BrowserEvents.KEYPRESS:
				handleKeyPressed((KeyboardEvent) event);
				break;
			case BrowserEvents.KEYDOWN:
				handleKeyDown((KeyboardEvent) event);
				break;
			default:
				break;
		}
	}

	private void handleKeyPressed(KeyboardEvent event) {
		int keyCode = DOM.getKeyCode(event);

		switch (keyCode) {
			case GWTKeycodes.KEY_ENTER:
			case GWTKeycodes.KEY_ESCAPE:
			case GWTKeycodes.KEY_BACKSPACE:
				getActiveTreeItem()
						.getMathField()
						.getKeyListener()
						.onKeyPressed(new KeyEvent(
								keyCode, 0, (char) Dom.getCharCode(event), KeyEvent.KeyboardType.EXTERNAL));
				break;
			default:
				getActiveTreeItem()
						.getMathField()
						.getKeyListener()
						.onKeyTyped(new KeyEvent(
								keyCode, 0, (char) Dom.getCharCode(event), KeyEvent.KeyboardType.EXTERNAL));
				break;
		}
	}

	private void handleKeyDown(KeyboardEvent event) {
		String keyCode = event.code;

		if (Js.isFalsy(keyCode) && Browser.isIPad()) {
			String arrowType = Browser.getIOSArrowKeys(event);
			if (arrowType != null) {
				keyCode = arrowType;
			}
		}
		switch (keyCode) {
			case "Backspace":
				if (Browser.isAndroid()) {
					getActiveTreeItem()
							.getMathField()
							.getKeyListener()
							.onKeyPressed(new KeyEvent(
									DOM.getKeyCode(event),
									0,
									(char) Dom.getCharCode(event),
									KeyEvent.KeyboardType.EXTERNAL));
				}
				break;
			case "ArrowLeft":
			case "ArrowRight":
			case "ArrowUp":
			case "ArrowDown":
				getActiveTreeItem()
						.getMathField()
						.getKeyListener()
						.onKeyPressed(new KeyEvent(
								DOM.getKeyCode(event),
								0,
								(char) Dom.getCharCode(event),
								KeyEvent.KeyboardType.EXTERNAL));
				event.stopPropagation();
				break;
			default:
				break;
		}
	}

	/**
	 * schedule a repaint
	 */
	public void deferredRepaint() {
		repaintScheduler.requestAnimationFrame(repaintCallback);
	}

	/**
	 * Repaint sliders in next animation frame
	 */
	public void deferredRepaintSliders() {
		repaintScheduler.requestAnimationFrame(repaintSlidersCallback);
	}

	/**
	 * timer system suggests a repaint
	 */
	@Override
	public boolean suggestRepaint() {
		// repaint sliders as fast as possible

		if (isShowing()) {
			deferredRepaintSliders();
		}

		if (waitForRepaint == TimerSystemW.SLEEPING_FLAG) {
			return false;
		}

		if (waitForRepaint == TimerSystemW.REPAINT_FLAG) {
			if (isShowing()) {
				deferredRepaint();
				waitForRepaint = TimerSystemW.SLEEPING_FLAG;
			}
			return true;
		}

		waitForRepaint--;
		return true;
	}

	@Override
	public void repaintView() {
		app.ensureTimerRunning();
		if (waitForRepaint == TimerSystemW.SLEEPING_FLAG) {
			waitForRepaint = TimerSystemW.ALGEBRA_LOOPS;
		}
	}

	/**
	 * Make sure we repaint all updated objects in nodes that were collapsed
	 * before
	 */
	@Override
	public void onOpen(OpenEvent<TreeItem> event) {
		this.deferredRepaint();
	}

	@Override
	public int getViewID() {
		return App.VIEW_ALGEBRA;
	}

	/**
	 * updates node of GeoElement geo (needed for highlighting)
	 *
	 */
	@Override
	public void update(GeoElement geo) {
		long start = System.currentTimeMillis();
		RadioTreeItem item = nodeTable.get(geo);

		if (item != null) {
			repaint(item);
			cancelEditingIfHasBeenEdited(item);
			if (AlgebraItem.shouldShowSlider(geo)) {
				updateItemFor(geo);
			}
		}
		GeoGebraProfiler.addAlgebra(System.currentTimeMillis() - start);
	}

	private void repaint(RadioTreeItem item) {
		item.updateOnNextRepaint();
		repaintView();
	}

	private void cancelEditingIfHasBeenEdited(RadioTreeItem item) {
		/*
		 * Cancel editing if the updated geo element has been edited, but
		 * not otherwise because editing geos while animation is running
		 * won't work then (ticket #151).
		 */
		if (isEditItem() && item.getController().isEditing()) {
			item.cancelEditing();
		}
	}

	private void updateItemFor(GeoElement element) {
		if (element instanceof GeoNumeric && !element.isSetEuclidianVisible()) {
			((GeoNumeric) element).initAlgebraSlider();
		}
	}

	/**
	 * Repaints the whole AV tree, item by item.
	 */
	public void doRepaint() {
		if (isExpanded()) {
			resolvePendingAdditions();
		}
		Object geo;
		// suppose that the add operations have been already done elsewhere
		for (int i = 0; i < getItemCount(); i++) {
			TreeItem ti = getItem(i);
			if (ti instanceof CheckboxTreeItem) {
				CheckboxTreeItem.as(ti).repaint();

			} else {
				geo = getItem(i).getUserObject();
				if (geo instanceof GeoElement) {
					RadioTreeItem.as(ti).repaint();
				} else if (ti.getWidget() instanceof GroupHeader) {
					((GroupHeader) ti.getWidget()).setText(ti.getUserObject().toString());
					if (ti.getState()) {
						repaintChildren(ti);
					}
				}
			}
		}
		if (inputPanelLatex != null) {
			inputPanelLatex.setPixelRatio(app.getPixelRatio());
		}
	}

	private void resolvePendingAdditions() {
		addOnRepaint.removeIf(entry -> !shouldShow(entry));
		for (GeoElement el : addOnRepaint) {
			doAdd(el);
		}
		if (!addOnRepaint.isEmpty()) {
			if (inputPanelLatex != null && scrollOnRepaint) {
				inputPanelLatex.updateUIforInput();
				Scheduler.get().scheduleDeferred(() -> {
					inputPanelLatex.updateButtonPanelPosition();
					getAlgebraDockPanel().scrollAVToBottom();
				});
			}
			updateSelection();
		}
		addOnRepaint.clear();
		scrollOnRepaint = false;
	}

	private void doAdd(GeoElement geo) {
		AlgebraItem.initForAlgebraView(geo);
		int oldWidth = getOffsetWidth();
		TreeItem parent = getParentNode(geo, geo.getLayer());
		RadioTreeItem node = itemFactory.createAVItem(geo);

		addRadioTreeItem(parent, node);

		// offset width may be 0 when not attached to DOM
		int currentWidth = getOffsetWidth();
		if (currentWidth != oldWidth && currentWidth != 0) {
			resize(0);
		}
		node.setItemWidth(currentWidth == 0 ? getFullWidth() : currentWidth);

		boolean wasEmpty = isNodeTableEmpty();
		nodeTable.put(geo, node);
		if (wasEmpty) {
			if (this.inputPanelLatex != null) {
				this.inputPanelLatex.updateGUIFocus(false);
			}
		}

		// ensure that the leaf with the new object is visible
		parent.setState(true);
	}

	/**
	 * updates only GeoNumerics; used for animated
	 */
	private void doRepaintSliders() {
		switch (treeMode) {
			case ORDER:
				repaintSlidersOrder();
				break;
			case TYPE:
			case LAYER:
				for (int i = 0; i < getItemCount(); i++) {
					repaintSlidersDependent(getItem(i));
				}
				break;
			case DEPENDENCY:
				repaintSlidersDependent(this.indNode);
				break;
			default:
				break;
		}
	}

	private static void repaintSlidersDependent(TreeItem ti) {
		if (ti != null) {
			for (int j = 0; j < ti.getChildCount(); j++) {
				repaintSliderNode(ti.getChild(j));
			}
		}
	}

	private void repaintSlidersOrder() {
		for (int j = 0; j < getItemCount(); j++) {
			repaintSliderNode(getItem(j));
		}
	}

	private static void repaintSliderNode(TreeItem ti) {
		if (ti instanceof SliderTreeItemRetex) {
			((SliderTreeItemRetex) ti).repaint();
		}
	}

	private static void repaintChildren(TreeItem item) {
		for (int j = 0; j < item.getChildCount(); j++) {
			if (item.getChild(j) instanceof RadioTreeItem) {
				RadioTreeItem.as(item.getChild(j)).repaint();
			}
		}
	}

	private void updateCollapsedNodesIndices() {

		// no collapsed nodes
		if (getTreeMode() == SortMode.ORDER) {
			getSettings().setCollapsedNodesNoFire(null);
			return;
		}
		if (getSettings().getCollapsedNodes() != null
				&& !getSettings().getCollapsedNodes().isEmpty()) {
			resolvePendingAdditions();
		}
		List<Integer> collapsedNodes = new ArrayList<>();

		for (int i = 0; i < getItemCount(); i++) {
			TreeItem node = getItem(i);
			if (!node.getState() && node.getWidget() instanceof GroupHeader) {
				collapsedNodes.add(i);
			}
		}
		getSettings().setCollapsedNodesNoFire(collapsedNodes);
	}

	private AlgebraSettings getSettings() {
		return app.getSettings().getAlgebra();
	}

	/**
	 * @return The display mode of the tree, see MODE_DEPENDENCY, MODE_TYPE
	 */
	@Override
	public SortMode getTreeMode() {
		return treeMode;
	}

	/**
	 * @param sortMode
	 *            Either AlgebraView.MODE_DEPENDENCY or AlgebraView.MODE_TYPE
	 */
	@Override
	public void setTreeMode(SortMode sortMode) {
		if (getTreeMode() == sortMode) {
			return;
		}

		clearView();

		this.treeMode = sortMode;
		initModel();

		kernel.notifyAddAll(this);
		setLabels();
	}

	/**
	 * returns settings in XML format
	 *
	 * @param sb
	 *            string builder
	 */
	public void getXML(XMLStringBuilder sb) {
		updateCollapsedNodesIndices();
		getSettings().getXML(sb, showAuxiliaryObjects());
	}

	/**
	 * @return whether auxiliary objects are showing
	 */
	private boolean showAuxiliaryObjects() {
		return app.showAuxiliaryObjects;
	}

	/**
	 * @param flag
	 *            whether to show auxiliary
	 */
	public void setShowAuxiliaryObjects(boolean flag) {
		if (this.isShowingAuxiliaryObjects == flag) {
			return;
		}
		isShowingAuxiliaryObjects = flag;
		app.showAuxiliaryObjects = flag;

		cancelEditItem();

		if (flag) {
			clearView();

			if (getTreeMode() == SortMode.DEPENDENCY) {
				addItem(auxiliaryNode);
			}
			kernel.notifyAddAll(this);
		} else {
			// if we're listing the auxiliary objects in a single leaf we can
			// just remove that leaf, but for type-based categorization those
			// auxiliary nodes might be scattered across the whole tree,
			// therefore we just rebuild the tree
			if (getTreeMode() == SortMode.DEPENDENCY) {
				if (auxiliaryNode.getParentItem() != null) {
					removeItem(auxiliaryNode);
				}
			} else {
				clearView();
				kernel.notifyAddAll(this);
			}
		}
	}

	/**
	 * apply the settings
	 */
	public void applySettings() {

		if (!settingsChanged) {
			// that means that no settings were stored in the file: reset
			// settings to have default
			AlgebraSettings settings = getSettings();
			settings.reset();
			settingsChanged(settings);
		}

		settingsChanged = false;

		// auxiliary objects
		setShowAuxiliaryObjects(showAuxiliaryObjectsSettings);

		// collapsed nodes
		if (getSettings().getCollapsedNodes() == null) {
			return;
		}
		setAnimationEnabled(false);
		for (int i : getSettings().getCollapsedNodes()) {
			TreeItem node = getItem(i);
			if (node != null) {
				node.setState(false);
				if (node.getWidget() instanceof GroupHeader) {
					((GroupHeader) node.getWidget()).setChecked(false);
				}
			}
		}
		setAnimationEnabled(true);
	}

	@Override
	public void settingsChanged(AlgebraSettings algebraSettings) {
		app.getAccessibilityManager().clearActiveCompositeFocus();
		setTreeMode(algebraSettings.getTreeMode());
		showAuxiliaryObjectsSettings = algebraSettings.getShowAuxiliaryObjects();

		settingsChanged = true;
		resetItems(false);
		inputPanelLatex = null;
		prepareInputPanel();
		if (inputPanelTreeItem != null) {
			removeItem(inputPanelTreeItem);
			if (inputPanelLatex != null) {
				inputPanelTreeItem = asPlainTreeItem(inputPanelLatex);
			}
			styleInputPanel();
			addItem(inputPanelTreeItem);
		}

		rebuildComposites();
	}

	private void rebuildComposites() {
		for (int i = 0; i < getItemCount(); i++) {
			TreeItem item = getItem(i);
			if (item instanceof RadioTreeItem ri) {
				ri.rebuild();
			}
		}
	}

	private void styleInputPanel() {
		if (inputPanelLatex instanceof LinearNotationTreeItem) {
			inputPanelTreeItem.addStyleName("avItem");
		} else {
			inputPanelTreeItem.addStyleName("avInputItem");
		}
		if (inputPanelLatex != null) {
			inputPanelLatex
					.getWidget()
					.getElement()
					.getParentElement()
					.addClassName("newRadioButtonTreeItemParent");
			inputPanelLatex.addDummyLabel();
		}
	}

	/**
	 * Fill this view and attach it to kernel
	 */
	public void attachView() {

		if (attached) {
			return;
		}
		attached = true;
		clearView();
		kernel.notifyAddAll(this);
		applySettings();
		kernel.attach(this);

		/*
		 * if (treeMode == SortMode.DEPENDENCY) { indNode.setState(true);
		 * depNode.setState(true); if (auxiliaryNode.getParentItem() != null) {
		 * auxiliaryNode.setState(true); } }
		 */
	}

	/**
	 * Detach this from kernel
	 */
	public void detachView() {
		kernel.detach(this);
		clearView();
		attached = false;
	}

	/**
	 * Method to initialize the tree model of the current tree mode. This method
	 * should be called whenever the tree mode is changed, it won't initialize
	 * anything if not necessary.
	 *
	 * This method will also actually change the model of the tree.
	 */
	private void initModel() {
		// build default tree structure
		switch (treeMode) {
			default:
			case DEPENDENCY:
				initDependencyOrder();
				break;
			case ORDER:
				initConstructionOrder();
				break;
			case TYPE:
				initTypeOrder();
				break;
			case LAYER:
				initLayer();
				break;
		}
	}

	private void initDependencyOrder() {
		// don't re-init anything
		if (depNode == null || indNode == null || auxiliaryNode == null) {
			depNode = new AVTreeItem(); // dependent objects
			indNode = new AVTreeItem();
			auxiliaryNode = new AVTreeItem();
		}

		// set the root
		clear();
		addItem(indNode);
		addItem(depNode);

		// add auxiliary node if necessary
		if (app.showAuxiliaryObjects) {
			if (auxiliaryNode.getTree() != this) {
				addItem(auxiliaryNode);
			}
		}
	}

	private void initConstructionOrder() {
		if (rootOrder == null) {
			// both rootOrder and AlgebraView will have the Tree items
			rootOrder = new AVTreeItem();
		}
		setUserObject(rootOrder, "", "");

		// always try to remove the auxiliary node
		if (app.showAuxiliaryObjects && auxiliaryNode != null) {
			removeAuxiliaryNode();
		}

		// set the root
		clear();
		if (isAlgebraInputVisible()) {
			// why is this here and not in case of DEPENDENCY, LAYER
			super.addItem(inputPanelTreeItem);
		}
	}

	private void initTypeOrder() {
		// don't re-init anything
		if (rootType == null) {
			rootType = new AVTreeItem();
			// setUserObject(rootType, "");
			typeNodesMap = new HashMap<>(5);
		}

		// always try to remove the auxiliary node
		if (app.showAuxiliaryObjects && auxiliaryNode != null) {
			removeAuxiliaryNode();
		}

		// set the root
		clear();
		if (isAlgebraInputVisible()) {
			// why is this here and not in case of DEPENDENCY, LAYER
			super.addItem(inputPanelTreeItem);
		}
	}

	private void initLayer() {
		// don't re-init anything
		if (rootLayer == null) {
			rootLayer = new AVTreeItem();
			layerNodesMap = new HashMap<>(10);
		}

		// always try to remove the auxiliary node
		if (app.showAuxiliaryObjects && auxiliaryNode != null) {
			removeAuxiliaryNode();
		}

		// set the root
		clear();
		if (isAlgebraInputVisible()) {
			// why is this here and not in case of DEPENDENCY, LAYER
			super.addItem(inputPanelTreeItem);
		} // addItem(rootLayer);
	}

	/**
	 * remove all from the tree
	 */
	private void clearTree() {
		switch (getTreeMode()) {
			default:
			case DEPENDENCY:
				indNode.removeItems();
				depNode.removeItems();
				auxiliaryNode.removeItems();
				break;
			case TYPE:
				removeItems();
				typeNodesMap.clear();
				break;
			case LAYER:
				removeItems();
				layerNodesMap.clear();
				break;
			case ORDER:
				rootOrder.removeItems();
				removeItems();
		}
	}

	/**
	 * set labels on the tree
	 */
	private void setTreeLabels() {
		TreeItem node;
		switch (getTreeMode()) {
			case DEPENDENCY:
				setUserObject(indNode, loc.getMenu("FreeObjects"), "1");
				setUserObject(depNode, loc.getMenu("DependentObjects"), "2");
				setUserObject(auxiliaryNode, loc.getMenu("AuxiliaryObjects"), "3");
				break;
			case TYPE:
				for (Entry<String, TreeItem> entry : typeNodesMap.entrySet()) {
					String key = entry.getKey();
					node = entry.getValue();
					setUserObject(node, loc.getMenu(key), key);
				}
				break;
			case LAYER:
				for (Entry<Integer, TreeItem> entry : layerNodesMap.entrySet()) {
					Integer key = entry.getKey();
					node = entry.getValue();
					setUserObject(node, loc.getPlain("LayerA", key.toString()), key.toString());
				}
				break;
			case ORDER:
				break;
		}
		// if (lastLang == null || !lastLang.equals(loc.getLocaleStr())) {
		rebuildItems();
		// }
	}

	/**
	 *
	 * @param geo
	 *            element
	 * @param forceLayer
	 *            override layer stored in Geo
	 * @return parent node of this geo
	 */
	private TreeItem getParentNode(GeoElement geo, int forceLayer) {
		TreeItem parent;

		switch (treeMode) {
			case DEPENDENCY:
				if (geo.isAuxiliaryObject()) {
					parent = auxiliaryNode;
				} else if (geo.isIndependent()) {
					parent = indNode;
				} else {
					parent = depNode;
				}
				break;
			case TYPE:
				// get type node
				String typeString = geo.getTypeStringForAlgebraView();
				parent = typeNodesMap.get(typeString);

				// do we have to create the parent node?
				if (parent == null) {
					String transTypeString = geo.translatedTypeStringForAlgebraView();
					parent = new AVTreeItem(new InlineLabel(transTypeString));
					setUserObject(parent, transTypeString, typeString);
					typeNodesMap.put(typeString, parent);

					// find insert pos
					int pos = getItemCount();
					for (int i = 0; i < pos; i++) {
						TreeItem child = getItem(i);
						String groupName = getGroupName(child);
						if (typeString.compareTo(groupName) < 0
								|| (child.getWidget() != null
										&& this.inputPanelTreeItem != null
										&& this.inputPanelTreeItem.getWidget() != null
										&& child.getWidget().equals(this.inputPanelTreeItem.getWidget()))) {
							pos = i;
							break;
						}
					}

					insertItem(pos, parent);
				}
				break;
			case LAYER:
				// get type node
				int layer = forceLayer > -1 ? forceLayer : geo.getLayer();
				parent = layerNodesMap.get(layer);

				// do we have to create the parent node?
				if (parent == null) {
					String layerStr = loc.getPlain("LayerA", layer + "");
					parent = new AVTreeItem(new InlineLabel(layerStr));

					setUserObject(parent, layerStr, layer + "");

					layerNodesMap.put(layer, parent);

					// find insert pos
					int pos = getItemCount();
					for (int i = 0; i < pos; i++) {
						TreeItem child = getItem(i);
						if (layerStr.compareTo(getGroupName(child)) < 0) {
							pos = i;
							break;
						}
					}

					insertItem(pos, parent);
				}
				break;
			case ORDER:
				parent = rootOrder;

				break;
			default:
				parent = null;
		}

		return parent;
	}

	private static String getGroupName(TreeItem child) {
		return child.getUserObject() instanceof String ? ((String) child.getUserObject()) : "_";
	}

	/**
	 * Assign element or element group to a given tree node
	 *
	 * @param ti
	 *            tree item
	 * @param label
	 *            (localized) label
	 * @param key
	 *            sorting key
	 */
	public void setUserObject(TreeItem ti, final String label, String key) {
		ti.setUserObject(label);
		GroupHeader group = new GroupHeader(
				this.app.getSelectionManager(),
				ti,
				label,
				key,
				SharedResources.INSTANCE.algebra_tree_open().getSafeUri(),
				SharedResources.INSTANCE.algebra_tree_closed().getSafeUri());
		group.getElement().getStyle().setFontSize(getFontSizeWeb(), Unit.PX);
		ti.setWidget(group);
	}

	/**
	 * Remove this node and prune empty branches
	 *
	 * @param node
	 *            node to be removed
	 */
	private void removeFromModel(TreeItem node) {
		node.remove();
		nodeTable.remove(node.getUserObject());
		if (node instanceof RadioTreeItem ri) {
			ri.unregisterCompositeFocus();
		}

		// remove the type branch if there are no more children
		switch (treeMode) {
			case DEPENDENCY:
			default:
				// do nothing
				break;
			case TYPE:
				String typeString = ((GeoElement) node.getUserObject()).getTypeStringForAlgebraView();
				TreeItem parent = typeNodesMap.get(typeString);

				// this has been the last node
				if (parent != null && parent.getChildCount() == 0) {
					typeNodesMap.remove(typeString);
					parent.remove();
				}
				break;
			case LAYER:
				removeFromLayer(((GeoElement) node.getUserObject()).getLayer());

				break;
			case ORDER:
				rootOrder.removeItem(node);
				if (getItemCount() > 0 && getItem(0) instanceof RadioTreeItem) {
					((RadioTreeItem) getItem(0)).setFirst(true);
				}
		}
	}

	private void removeFromLayer(int i) {
		TreeItem parent = layerNodesMap.get(i);

		// this has been the last node
		if ((parent != null) && parent.getChildCount() == 0) {
			layerNodesMap.remove(i);
			parent.remove();
		}
	}

	private void addRadioTreeItem(TreeItem parent, RadioTreeItem node) {
		// add node to model (alphabetically ordered)
		int pos = getInsertPosition(parent, node.geo, treeMode);

		if (pos == 0 && parent == rootOrder) {
			node.setFirst(true);
		}

		if (pos >= count(parent)) {
			if (treeMode == SortMode.LAYER) {
				if (isAlgebraInputVisible()) {
					removeItem(inputPanelTreeItem);
				}
				parent.addItem(node);
				if (isAlgebraInputVisible()) {
					super.addItem(inputPanelTreeItem);
				}

			} else {

				if (parent.equals(rootOrder)) {
					addItem(node);
				} else {
					parent.addItem(node);
				}
			}

		} else {
			try {

				if (parent.equals(rootOrder)) {
					insertItem(pos, node);
					updateIndices(pos);
				} else {
					parent.insertItem(pos, node);
				}
			} catch (IndexOutOfBoundsException e) {

				if (parent.equals(rootOrder)) {
					addItem(node);
				} else {
					parent.addItem(node);
				}
			}
		}
	}

	private int count(TreeItem parent) {
		return parent == this.rootOrder ? getItemCount() : parent.getChildCount();
	}

	/**
	 * adds a new node to the tree
	 */
	@Override
	public void add(GeoElement geo) {
		add(geo, true);
	}

	/**
	 * @param geo
	 *            element
	 * @param scroll
	 *            whether we may scroll down
	 */
	void add(GeoElement geo, boolean scroll) {
		if (!this.isAttachedToKernel()) {
			return;
		}

		cancelEditItem();
		this.isShowingAuxiliaryObjects = showAuxiliaryObjects();

		if (shouldShow(geo) && !nodeTable.containsKey(geo)) {

			// don't add auxiliary objects if the tree is categorized by type
			scrollOnRepaint |= scroll;
			addOnRepaint.add(geo);
			if (isExpanded() && !batchAdditions) {
				resolvePendingAdditions();
			} else {
				repaintView();
			}
		}
	}

	private boolean shouldShow(GeoElement geo) {
		return geo.isLabelSet()
				&& geo.showInAlgebraView()
				&& geo.isSetAlgebraVisible()
				&& (getTreeMode() == SortMode.DEPENDENCY
						|| showAuxiliaryObjects()
						|| !geo.isAuxiliaryObject());
	}

	@Override
	public void changeLayer(GeoElement geo, int oldLayer, int newLayer) {
		if (this.treeMode == SortMode.LAYER) {
			TreeItem node = nodeTable.get(geo);

			if (node != null) {
				node.remove();
				nodeTable.remove(geo);
				removeFromLayer(oldLayer);
			}

			this.add(geo, false);
		}
	}

	@Override
	public void remove(GeoElement geo) {
		doRemove(geo);
	}

	@Override
	public void doRemove(GeoElement geo) {
		addOnRepaint.remove(geo);
		TreeItem node = nodeTable.get(geo);
		if (node != null) {
			cancelEditItem();
			int firstUpdateIndex = indexOf(node);
			removeFromModel(node);
			if (firstUpdateIndex >= 0) {
				updateIndices(firstUpdateIndex);
			}
			if (inputPanelLatex != null) {
				inputPanelLatex.updateButtonPanelPosition();
				inputPanelLatex.setIndexLast();
			}
		}
	}

	private int indexOf(TreeItem node) {
		for (int i = 0; i < getItemCount(); i++) {
			if (node == getItem(i)) {
				return i;
			}
		}
		return -1;
	}

	private void updateIndices(int removeIndex) {
		for (int i = removeIndex; i < this.getItemCount(); i++) {
			TreeItem row = this.getItem(i);
			if (row instanceof RadioTreeItem) {
				((RadioTreeItem) row).setIndex(i + 1);
			}
		}
	}

	@Override
	public void clearView() {
		unregisterAllCompositeFocus();
		nodeTable.clear();
		addOnRepaint.clear();
		scrollOnRepaint = false;
		latexLoaded = false;
		clearTree();
		clearActiveItem();
		if (inputPanelLatex != null) {
			inputPanelLatex.setText("");
		}
		showAlgebraInput(false);
		maxItemWidth = 0;
	}

	private void unregisterAllCompositeFocus() {
		nodeTable.values().forEach(RadioTreeItem::unregisterCompositeFocus);
	}

	/**
	 * renames an element and sorts list
	 */
	@Override
	public void rename(GeoElement geo) {
		remove(geo);
		add(geo);
	}

	private void removeAuxiliaryNode() {
		removeItem(auxiliaryNode);
	}

	/**
	 * Gets the insert position for newGeo to insert it in alphabetical order in
	 * parent node. Note: all children of parent must have instances of
	 * GeoElement as user objects.
	 *
	 * @param parent
	 *            parent node
	 * @param newGeo
	 *            geo to be inserted
	 *
	 * @param mode
	 *            sort mode
	 * @return position
	 */
	public int getInsertPosition(TreeItem parent, GeoElement newGeo, SortMode mode) {

		// standard case: binary search
		int left = 0;
		int right = count(parent);
		if (right == 0) {
			return right;
		}
		// bigger then last?
		TreeItem node = getItem(parent, right - 1);
		if (node.getUserObject() == null) {
			if (right == 1) {
				return 0;
			}
			node = getItem(parent, right - 2);
			right--;
		}
		GeoElement geo2 = (GeoElement) node.getUserObject();

		if (compare(newGeo, geo2, mode)) {
			return right;
		}
		// binary search
		while (right > left) {
			int middle = (left + right) / 2;
			node = getItem(parent, middle);
			geo2 = (GeoElement) node.getUserObject();

			if (!compare(newGeo, geo2, mode)) {
				right = middle;
			} else {
				left = middle + 1;
			}
		}

		// insert at correct position
		return right;
	}

	private TreeItem getItem(TreeItem parent, int i) {
		return parent == rootOrder ? getItem(i) : parent.getChild(i);
	}

	/**
	 * Reset the algebra view if the mode changed.
	 */
	@Override
	public void setMode(int mode, ModeSetter m) {
		reset();
	}

	private static boolean compare(GeoElement geo1, GeoElement geo2, SortMode mode) {
		if (mode == SortMode.ORDER) {
			return geo1.getConstructionIndex() > geo2.getConstructionIndex()
					|| (geo1.getConstructionIndex() == geo2.getConstructionIndex()
							&& geo1.getParentAlgorithm() != null
							&& geo1.getParentAlgorithm().isBefore(geo1, geo2));
		}
		// alphabetical
		return GeoElement.compareLabels(
						geo1.getLabel(StringTemplate.defaultTemplate),
						geo2.getLabel(StringTemplate.defaultTemplate))
				> 0;
	}

	@Override
	public void updateAuxiliaryObject(GeoElement geo) {
		remove(geo);
		add(geo);
	}

	@Override
	public void reset() {
		cancelEditItem();
		repaintView();
		ensureSelectedItemVisible();
	}

	/**
	 * resets all fix labels of the View. This method is called by the
	 * application if the language setting is changed.
	 */
	@Override
	public void setLabels() {
		/*
		 * if (inputPanel != null) { inputPanel.setLabels(); }
		 */
		// TODO add button ?
		setTreeLabels();
		if (this.inputPanelLatex != null) {
			this.inputPanelLatex.setLabels();
		}
		if (this.styleBar != null) {
			this.styleBar.setLabels();
		}

		if (inputPanelLatex != null && app.getGuiManager().hasInputHelpPanel()) {
			app.getGuiManager().getInputHelpPanel().setLabels();
		}
		AriaHelper.setLabel(this, app.getLocalization().getMenu("Algebra"));
	}

	@Override
	public GeoElement getLastSelectedGeo() {
		return getSelectionCtrl().getLastSelectedGeo();
	}

	@Override
	public void setLastSelectedGeo(GeoElement geo) {
		getSelectionCtrl().setLastSelectedGeo(geo);
	}

	/**
	 * @return the RadioButtonTreeItem containing the input-box
	 */
	public @Nullable RadioTreeItem getInputTreeItem() {
		return inputPanelLatex;
	}

	/**
	 * @return currently edited tree item
	 */
	public RadioTreeItem getActiveTreeItem() {
		if (activeItem == null) {
			return this.inputPanelLatex;
		}
		return this.activeItem;
	}

	/**
	 * Create new input panel and add it
	 */
	public void setInputPanel() {

		// usually, inputPanel is here, but not in use (not attached)

		boolean inputJustCreated = inputPanelLatex == null;
		boolean forceKeyboard = inputJustCreated && GuiManagerW.mayForceKeyboard(app);
		RadioTreeItem inputPanel = prepareInputPanel();
		hideAlgebraInput();
		this.inputPanelTreeItem = asPlainTreeItem(inputPanel);
		styleInputPanel();

		if (inputJustCreated) {
			if (isNodeTableEmpty()) {
				inputPanel.updateGUIFocus(false);
			}
		}
		showAlgebraInput(forceKeyboard);
	}

	/**
	 * Make sure input panel exists and is not part of DOM
	 * @return input panel
	 */
	private @NonNull RadioTreeItem prepareInputPanel() {
		if (inputPanelLatex == null) {
			inputPanelLatex = isLinearNotation()
					? new LinearNotationTreeItem(kernel, this).initInput()
					: new LaTeXTreeItem(kernel, this).initInput();
		} else {
			inputPanelLatex.removeFromParent();
		}
		return inputPanelLatex;
	}

	private boolean isLinearNotation() {
		return getApp().isLinearNotation();
	}

	@Override
	public void setShowAlgebraInput(boolean show) {
		if (show) {
			showAlgebraInput(false);
		} else {
			hideAlgebraInput();
		}
	}

	@Override
	protected void updateAriaAttributes() {
		// the default implementation results in invalid roles
	}

	private void hideAlgebraInput() {
		if (!isAlgebraInputVisible()) {
			return;
		}
		super.removeItem(inputPanelTreeItem);
		inputPanelTreeItem = null;
	}

	private void showAlgebraInput(boolean forceKeyboard0) {
		if (!app.showAlgebraInput() || app.getInputPosition() != InputPosition.algebraView) {
			hideAlgebraInput();
			return;
		}
		Integer inputWidth = null;
		if (isAlgebraInputVisible()) {
			// note that hideAlgebraInput just does this
			// hideAlgebraInput();
			// except it also makes this null, no problem
			// ... or? still preferring to be safe
			if (inputPanelLatex != null) {
				inputWidth = inputPanelLatex.getWidget().getElement().getParentElement().getClientWidth();
			}
			super.removeItem(inputPanelTreeItem);

			// inputPanel.removeFromParent();//?
		}
		boolean inputJustCreated = inputPanelLatex == null;
		// open the keyboard (or show the keyboard-open-button)
		// when the application is started
		boolean forceKeyboard =
				inputJustCreated && (forceKeyboard0 || GuiManagerW.mayForceKeyboard(app));
		RadioTreeItem inputPanel = prepareInputPanel();

		inputPanelTreeItem = asPlainTreeItem(inputPanel);
		super.addItem(inputPanelTreeItem);
		inputPanel.setIndexLast();
		styleInputPanel();

		if (inputJustCreated) {
			if (isNodeTableEmpty()) {
				inputPanel.updateGUIFocus(false);
			}
		}

		if (isExpanded()) {
			if (forceKeyboard) {
				doShowKeyboard();
			} else if (inputJustCreated) {
				app.getAppletFrame().showKeyboardOnFocus();
			}
		}
		if (inputWidth != null) {
			inputPanel.setItemWidth(inputWidth);
		}
		updateFonts();
	}

	private TreeItem asPlainTreeItem(RadioTreeItem inputPanel) {
		TreeItem plainTreeItem = new TreeItem(inputPanel.getWidget());
		if (plainTreeItem.getElement().getChildNodes().getItem(0) instanceof Element el) {
			el.removeAttribute("role");
			el.removeAttribute("aria-level");
		}
		return plainTreeItem;
	}

	private boolean isExpanded() {
		return app.showView(App.VIEW_ALGEBRA)
				&& getAlgebraDockPanel().getTabId() == DockPanelData.TabIds.ALGEBRA;
	}

	private void doShowKeyboard() {
		Scheduler.get().scheduleDeferred(() -> {
			setActiveTreeItem(null);
			getApp().showKeyboard(inputPanelLatex, true);
		});
	}

	private boolean isAlgebraInputVisible() {
		return inputPanelTreeItem != null;
	}

	@Override
	public void addItem(TreeItem item) {
		// make sure the item is inserted before the inputPanel
		if (isAlgebraInputVisible()) {
			removeItem(inputPanelTreeItem);
		}
		super.addItem(item);
		if (isAlgebraInputVisible()) {
			super.addItem(inputPanelTreeItem);
		}
	}

	@Override
	protected boolean isKeyboardNavigationEnabled(TreeItem ti) {
		// keys should move the geos in the EV
		// if (isEditing())
		return false;
		// return super.isKeyboardNavigationEnabled(ti);
	}

	/**
	 * @return true if nodeTable is empty
	 */
	public boolean isNodeTableEmpty() {
		return this.nodeTable.isEmpty();
	}

	/**
	 * @param item
	 *            new active item
	 */
	public void setActiveTreeItem(RadioTreeItem item) {

		if (item == null) {
			getSelectionCtrl().clear();
		}

		boolean sameItem = activeItem == item;
		if (sameItem) {
			return;
		}

		stopCurrentEditor();

		if (activeItem != null) {
			updateRowSelection(activeItem.getGeo());
		}
		this.activeItem = item;
		//
		if (activeItem != null) {
			updateRowSelection(activeItem.getGeo());
		}
	}

	private void stopCurrentEditor() {
		if (getActiveTreeItem() != null) {
			getActiveTreeItem().getController().onEnter(false);
		}
	}

	/**
	 * Remove close button from active item
	 */
	public void removeCloseButton() {
		if (activeItem != null) {
			activeItem.removeCloseButton();
			stopCurrentEditor();
			// use setter to make sure current item is reset correctly
			clearActiveItem();
		}
	}

	/**
	 * Update the selection state of a row presenting a construction element.
	 * @param geo
	 *            construction element
	 */
	public void updateRowSelection(GeoElement geo) {
		RadioTreeItem node = nodeTable.get(geo);
		if (node == null) {
			return;
		}

		node.selectItem(geo.doHighlighting() || node == activeItem);
	}

	/**
	 * @param mayCreate
	 *            true if this may call constructor (otherwise it may return
	 *            null)
	 * @return {@link AlgebraStyleBarW}
	 */
	public AlgebraStyleBarW getStyleBar(boolean mayCreate) {
		if (mayCreate && this.styleBar == null) {
			this.styleBar = new AlgebraStyleBarW(app);
		}
		return this.styleBar;
	}

	@Override
	public void updateVisualStyle(GeoElement geo, GProperty prop) {
		update(geo);
		if (styleBar != null && geo.isLabelSet()) {
			styleBar.update(geo);
		}
	}

	@Override
	public void updatePreviewFromInputBar(
			GeoElement @NonNull [] geos, @Nullable GeoElement original) {
		RadioTreeItem activeTreeItem = getActiveTreeItem();
		if (activeTreeItem != null) {
			if (geos.length > 0) {
				activeTreeItem.previewValue(geos[0]);
			} else {
				activeTreeItem.clearPreviewAndSuggestions();
			}
		}
	}

	@Override
	public boolean isShowing() {
		return Dom.isAttachedAndVisible(this);
	}

	void cancelEditItem() {
		editItem = false;
		activeItem = null;
		setAnimationEnabled(true);
	}

	@Override
	public boolean isEditItem() {
		return editItem;
	}

	/**
	 * Starts the corresponding editor for geo.
	 */
	@Override
	public void startEditItem(GeoElement geo) {
		if (geo == null) {
			editItem = true;
			return;
		}
		geo.setAnimating(false);

		// open Object Properties for eg GeoImages
		// also for GeoPenStroke
		if (!geo.isAlgebraViewEditable()) {
			ArrayList<GeoElement> geos = new ArrayList<>();
			geos.add(geo);
			app.getDialogManager().showPropertiesDialog(geos);
			return;
		}

		getAlgebraDockPanel().saveAVScrollPosition();

		if (!geo.isPointOnPath() && !geo.isPointInRegion()) {
			// check for attached needed for F2 when Algebra View closed
			if (geo.isGeoText()
					&& ((GeoText) geo).isLaTeX()
					&& !geo.isTextCommand()
					&& !isLinearNotation()) {
				app.getDialogManager().showRedefineDialog(geo, true);
				return;
			}
			if ((!geo.isIndependent() && !(geo.getParentAlgorithm() instanceof AlgoCurveCartesian))
					|| !attached) {
				if (geo.isRedefineable()) {
					redefine(geo);
				}
				return;
			}

			if (!geo.isChangeable()) {
				if (geo.isProtected(EventType.UPDATE)) {
					app.showError(Errors.AssignmentToFixed);
					return;
				} else if (geo.isRedefineable()
						&& !(geo.getParentAlgorithm() instanceof AlgoCurveCartesian)) {
					redefine(geo);
					return;
				} else if (!(geo.getParentAlgorithm() instanceof AlgoCurveCartesian)) {
					return;
				}
			}
		}

		RadioTreeItem node = nodeTable.get(geo);

		if (node != null) {
			editItem = true;
			setAnimationEnabled(false);
			expandAVToItem(node);
			node.enterEditMode(geo.isPointOnPath() || geo.isPointInRegion());
		}
	}

	/**
	 * Expand AV to make space for editing a specific item
	 *
	 * @param ri
	 *            edited item
	 */
	void expandAVToItem(RadioTreeItem ri) {
		if (app.isUnbundled()) {
			return;
		}
		int editedWidth = ri.getWidthForEdit();

		int expanded = Math.max(editedWidth, userWidth);
		expandWidth(expanded);
		setWidths(expanded);
	}

	private void redefine(GeoElement geo) {
		if (geo.getParentAlgorithm() instanceof AlgoDependentText) {
			app.getDialogManager().showRedefineDialog(geo, true);
			return;
		}
		RadioTreeItem node = nodeTable.get(geo);

		if (node != null) {
			editItem = true;
			setAnimationEnabled(false);
			expandAVToItem(node);
			if (!node.enterEditMode(false)) {
				cancelEditItem();
				app.getDialogManager().showRedefineDialog(geo, true);
			}
		}
	}

	/**
	 *
	 * @param geo
	 *            element
	 */
	public void dragStart(GeoElement geo) {
		setDraggedGeo(geo);
	}

	@Override
	public GeoElement getDraggedGeo() {
		return draggedGeo;
	}

	private void setDraggedGeo(GeoElement draggedGeo) {
		this.draggedGeo = draggedGeo;
	}

	@Override
	public boolean hasFocus() {
		// unimplemented
		return false;
	}

	@Override
	public @Nullable ScreenReaderAdapter getScreenReaderAdapter() {
		elemental2.dom.Element activeElement = DomGlobal.document.activeElement;
		if (!allowScreenReaderForInput
				&& activeElement != null
				&& CopyPasteW.incorrectTarget(activeElement)) {
			return null;
		}
		return readerWidget;
	}

	/**
	 * Move from the AV input without blurring it before focus traversal finds the current item.
	 *
	 * @param reverse whether to move backwards
	 * @return whether focus was handled
	 */
	boolean focusAdjacentFromInput(boolean reverse) {
		allowScreenReaderForInput = true;
		try {
			return reverse
					? app.getAccessibilityManager().focusPrevious(AccessibilityGroup.ALGEBRA_ITEM)
					: app.getAccessibilityManager().focusNext(AccessibilityGroup.ALGEBRA_ITEM);
		} finally {
			allowScreenReaderForInput = false;
		}
	}

	@Override
	protected void onLoad() {
		// this may be important if the view is added/removed from the DOM
		super.onLoad();
		repaintView();
	}

	/*
	 * private int resizedWidth;* Not used in Web so far. Will not work with
	 * JLM.
	 */
	private void updateFonts() {
		if (mqFontSize != getFontSizeWeb()) {
			mqFontSize = getFontSizeWeb();
			if (inputPanelLatex != null) {
				inputPanelLatex.updateFonts();
			}
		}
	}

	/**
	 * @param ratio
	 *            pixel ratio
	 */
	public void setPixelRatio(double ratio) {
		updateFonts();
		rebuildItems();
	}

	private void rebuildItems() {
		for (int i = 0; i < getItemCount(); i++) {
			TreeItem ti = getItem(i);
			if (!updateAndSetLabels(ti)) {
				if (ti.getWidget() instanceof GroupHeader) {
					ti.getWidget().getElement().getStyle().setFontSize(getFontSizeWeb(), Unit.PX);
					for (int j = 0; j < ti.getChildCount(); j++) {
						updateAndSetLabels(ti.getChild(j));
					}
				}
			}
		}
		this.repaintView();
	}

	private int getFontSizeWeb() {
		return app.getSettings().getFontSettings().getAppFontSize();
	}

	private static boolean updateAndSetLabels(TreeItem ti) {
		if (ti instanceof RadioTreeItem) {
			RadioTreeItem.as(ti).updateOnNextRepaint();
			RadioTreeItem.as(ti).setLabels();
			return true;
		}
		return false;
	}

	/**
	 * Update items for new window size / pixel ratio
	 *
	 * @param minWidth
	 *            minimal width
	 */
	public void resize(int minWidth) {
		int resizedWidth = getAlgebraDockPanel().getInnerWidth();
		setWidths(Math.max(minWidth, resizedWidth));
		if (activeItem != null) {
			activeItem.updateButtonPanelPosition();
		}
	}

	/*
	 * AV DockPanel resizing rules:
	 *
	 * avWidth: the current width of AV dock panel.
	 *
	 * userWidth: the width that user sets using the splitter.
	 *
	 * editedWidth: width of the current edited item.
	 *
	 *
	 * width of InputTreeItem must be maxItemWidth when it is not on focus, to
	 * preserve its 'blue line' border. On focus its width must be avWidth
	 * userWidth should change only if user changes it.
	 *
	 * Expanding AV dock panel
	 *
	 * When user starts to edit an item, AV dock panel should be resized to:
	 *
	 * - avWidth: if the avWidth is less than the edited item's width
	 *
	 * - userWidth: if userWidth is greater than both editedWidth and avWidth
	 *
	 */

	private void setWidths(int width) {
		if (inputPanelLatex != null) {
			inputPanelLatex.setItemWidth(width);
			inputPanelLatex.reposition();
		}

		for (int i = 0; i < getItemCount(); i++) {
			TreeItem ti = getItem(i);
			if (ti instanceof RadioTreeItem) {
				RadioTreeItem ri = RadioTreeItem.as(ti);
				ri.setItemWidth(width);
			} else if (ti.getWidget() instanceof GroupHeader) {
				for (int j = 0; j < ti.getChildCount(); j++) {
					if (ti.getChild(j) instanceof RadioTreeItem) {
						RadioTreeItem.as(ti.getChild(j)).setItemWidth(width);
					}
				}
			}
		}
	}

	/**
	 * Update highlighting of rows
	 */
	public void updateSelection() {
		if (selectionCtrl.isEmpty()) {
			removeCloseButton();
		}

		for (int i = 0; i < getItemCount(); i++) {
			TreeItem ti = getItem(i);
			if (ti instanceof RadioTreeItem) {
				GeoElement geo = RadioTreeItem.as(ti).getGeo();
				if (geo != null) {
					updateRowSelection(geo);
				}

			} else if (ti.getWidget() instanceof GroupHeader) {

				for (int j = 0; j < ti.getChildCount(); j++) {
					if (ti.getChild(j) instanceof RadioTreeItem) {
						GeoElement geo = RadioTreeItem.as(ti.getChild(j)).getGeo();
						if (geo != null) {
							updateRowSelection(geo);
						}
					}
				}
			}
		}
	}

	/**
	 * Reset active item to null
	 */
	public void clearActiveItem() {
		activeItem = null;
	}

	/**
	 * Finish editing and update currently edited item.
	 */
	public void resetItems(boolean unused) {
		MinMaxPanel.closeMinMaxPanel();

		cancelEditItem();
		stopCurrentEditor();
		restoreWidth(false);
	}

	/**
	 * @return selection controller
	 */
	public AVSelectionController getSelectionCtrl() {
		return selectionCtrl;
	}

	@Override
	public boolean isAttachedToKernel() {
		return attached;
	}

	private static void addLeaf(HasTreeItems printItem, RadioTreeItem leaf) {
		RadioTreeItem printLeaf = leaf.copy();
		printItem.addItem(printLeaf);

		printLeaf.repaint();
	}

	@Override
	public void getPrintable(FlowPanel pPanel, Runnable enablePrintBtn) {
		Tree printTree = new Tree();

		pPanel.clear();

		DrawEquationW.setPrintScale(10);

		for (int i = 0; i < this.getItemCount(); i++) {
			TreeItem item = this.getItem(i);

			if (item instanceof RadioTreeItem) {
				addLeaf(printTree, (RadioTreeItem) item);
			} else if (item != inputPanelTreeItem) {

				TreeItem printItem = new TreeItem();
				printItem.setText(item.getText());
				for (int j = 0; j < item.getChildCount(); j++) {
					TreeItem leaf = item.getChild(j);
					if (leaf instanceof RadioTreeItem) {
						addLeaf(printItem, (RadioTreeItem) leaf);
					}
				}

				printItem.setState(true);
				printTree.addItem(printItem);
			}
		}

		DrawEquationW.setPrintScale(1);

		pPanel.add(printTree);

		enablePrintBtn.run();
	}

	/**
	 * The full width of this view: either the widest item or current offset
	 * width
	 *
	 * @return the max item width.
	 */
	public int getFullWidth() {
		int avWidth = getAlgebraDockPanel().getInnerWidth();
		if (app.isUnbundled()) {
			return avWidth;
		}
		return Math.max(maxItemWidth, avWidth);
	}

	/**
	 * Algebra View is expanded to the item's width when editing.
	 *
	 * @param width
	 *            The width to expand.
	 */
	public void expandWidth(int width) {
		if (app.isUnbundled() || width < getOffsetWidth()) {
			return;
		}

		AlgebraPanelInterface avDockPanel = getAlgebraDockPanel();
		DockSplitPaneW splitPane = avDockPanel.getParentSplitPane();
		if (splitPane == null
				|| splitPane.getOrientation() == SwingConstants.VERTICAL_SPLIT
				|| splitPane.isCenter(avDockPanel)) {
			return;
		}

		splitPane.setWidgetSize(avDockPanel.asWidget(), width);
		avDockPanel.deferredOnResize();
	}

	/**
	 * Restores AV original size before editing, if it has been expanded.
	 *
	 * @param force
	 *            whether to force this over the canceling timer
	 */
	public void restoreWidth(boolean force) {
		if (!force && CancelEventTimer.cancelAVRestoreWidth()) {
			return;
		}

		if (app.isUnbundled()) {
			return;
		}
		AlgebraPanelInterface avDockPanel = getAlgebraDockPanel();
		DockSplitPaneW avParent = getAlgebraDockPanel().getParentSplitPane();
		if (avParent == null
				|| userWidth == 0
				|| avParent.getOrientation() == SwingConstants.VERTICAL_SPLIT) {
			return;
		}
		int w = userWidth;
		// normally the "center" orientation should be handled by the
		// VERTICAL_SPLIT check above
		if (!avParent.isCenter(avDockPanel)) {
			if (avParent.getWidgetSize(avDockPanel.asWidget()) != w) {
				avParent.setWidgetSize(avDockPanel.asWidget(), w);
				avDockPanel.deferredOnResize();
			}
		}
	}

	/**
	 * @return algebra dock panel
	 */
	AlgebraPanelInterface getAlgebraDockPanel() {
		return (AlgebraPanelInterface)
				app.getGuiManager().getLayout().getDockManager().getPanel(App.VIEW_ALGEBRA);
	}

	/**
	 * @return whether active element is the input row
	 */
	public boolean isInputActive() {
		return activeItem == inputPanelLatex;
	}

	/**
	 * Flag to determine whether we can render elements as LaTeX synchronously.
	 * When false, render as text temporarily.
	 *
	 * @return whether LaTeX is already loaded
	 */
	public boolean isLaTeXLoaded() {
		return latexLoaded;
	}

	/**
	 * Notify that LaTeX was loaded
	 */
	public void setLaTeXLoaded() {
		latexLoaded = true;
	}

	/**
	 * Gets the TreeItem associated with the geo.
	 *
	 * @param geo
	 *            the element to look for.
	 * @return the TreeItem with the geo.
	 */
	public RadioTreeItem getNode(GeoElement geo) {
		return nodeTable.get(geo);
	}

	/**
	 * @param userWidth
	 *            width determined by user resizing
	 */
	public void setUserWidth(int userWidth) {
		MinMaxPanel.closeMinMaxPanel();
		this.userWidth = userWidth;
	}

	/**
	 * Set AV width to current offset width or default if not attached
	 */
	public void setDefaultUserWidth() {
		int w = getOffsetWidth();
		setUserWidth(w > 0 ? w : getDefaultAVWidth());
	}

	private int getDefaultAVWidth() {
		return (int) (app.getWidth() * PerspectiveDecoder.landscapeRatio(app, app.getWidth()));
	}

	/**
	 * Open settings menu for geo.
	 *
	 * @param geo
	 *            to open settings for.
	 */
	public void openMenuFor(GeoElement geo) {
		RadioTreeItem ti = nodeTable.get(geo);
		if (ti != null) {
			ti.openMoreMenu();
		}
	}

	/**
	 * @return factory that creates slider/checkbox/text/default elements as
	 *         needed
	 */
	public ItemFactory getItemFactory() {
		return itemFactory;
	}

	/**
	 * @return application
	 */
	public AppW getApp() {
		return app;
	}

	public GeoSelectionCallback getSelectionCallback() {
		return selectionCallback;
	}

	/**
	 * Reset the header (+ in graphing, number in scientific) after app switch
	 */
	public void resetInputItemHeader() {
		if (inputPanelLatex != null) {
			inputPanelLatex.resetItemHeader();
		}
	}

	@Override
	public String getCanvasBase64WithTypeString() {
		HTMLCanvasElement canvas = (HTMLCanvasElement) DomGlobal.document.createElement("canvas");
		canvas.width = THUMBNAIL_SIZE;
		canvas.height = THUMBNAIL_SIZE;
		CanvasRenderingContext2D context = Js.uncheckedCast(canvas.getContext("2d"));
		context.scale(THUMBNAIL_SCALE, THUMBNAIL_SCALE);
		AlgebraCanvasExporter ax =
				new AlgebraCanvasExporter(this, context, (int) (THUMBNAIL_SIZE / THUMBNAIL_SCALE));
		ax.paintToCanvas(0, 0);
		return canvas.toDataURL();
	}

	void setBatchAdditions(boolean batchAdditions) {
		this.batchAdditions = batchAdditions;
		if (!this.batchAdditions) {
			doRepaint();
		}
	}

	private void focusAfterRead() {
		if (readerWidget == null || readerWidget.getElement() != Dom.getActiveElement()) {
			FocusUtil.focusNoScroll(getElement());
		}
	}
}
