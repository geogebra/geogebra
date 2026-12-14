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

import static org.geogebra.web.html5.gui.util.FocusUtil.makeFocusable;

import java.util.List;
import java.util.Set;

import org.geogebra.common.GeoGebraConstants;
import org.geogebra.common.awt.GColor;
import org.geogebra.common.euclidian.event.PointerEventType;
import org.geogebra.common.gui.AccessibilityGroup;
import org.geogebra.common.gui.AccessibilityManagerInterface;
import org.geogebra.common.gui.SetLabels;
import org.geogebra.common.gui.view.algebra.AlgebraItem;
import org.geogebra.common.gui.view.algebra.AlgebraOutputFormat;
import org.geogebra.common.gui.view.algebra.AlgebraOutputFormatFilter;
import org.geogebra.common.gui.view.algebra.EvalInfoFactory;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.algos.AlgoFractionText;
import org.geogebra.common.kernel.algos.AlgoPointOnPath;
import org.geogebra.common.kernel.commands.EvalInfo;
import org.geogebra.common.kernel.geos.DescriptionMode;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoText;
import org.geogebra.common.kernel.geos.HasSymbolicMode;
import org.geogebra.common.kernel.kernelND.GeoElementND;
import org.geogebra.common.main.App;
import org.geogebra.common.main.Localization;
import org.geogebra.common.main.error.ErrorHandler;
import org.geogebra.common.main.settings.AlgebraStyle;
import org.geogebra.common.plugin.EventType;
import org.geogebra.common.util.AsyncOperation;
import org.geogebra.common.util.IndexHTMLBuilder;
import org.geogebra.common.util.ManualPage;
import org.geogebra.common.util.StringUtil;
import org.geogebra.common.util.shape.Rectangle;
import org.geogebra.editor.share.syntax.SyntaxController;
import org.geogebra.editor.share.syntax.SyntaxHint;
import org.geogebra.editor.share.syntax.SyntaxTooltipUpdater;
import org.geogebra.editor.share.util.Unicode;
import org.geogebra.editor.web.MathFieldW;
import org.geogebra.gwtutil.NavigatorUtil;
import org.geogebra.web.full.css.MaterialDesignResources;
import org.geogebra.web.full.gui.inputbar.AlgebraInputW;
import org.geogebra.web.full.gui.inputbar.HasHelpButton;
import org.geogebra.web.full.gui.inputbar.InputBarHelpPanelW;
import org.geogebra.web.full.gui.inputbar.InputBarHelpPopup;
import org.geogebra.web.full.gui.inputbar.WarningErrorHandler;
import org.geogebra.web.full.gui.inputfield.AutoCompletePopup;
import org.geogebra.web.full.gui.layout.panels.AlgebraPanelInterface;
import org.geogebra.web.full.gui.view.FocusablePartW;
import org.geogebra.web.full.gui.view.algebra.compositefocus.AVCompositeFocusAssembler;
import org.geogebra.web.full.gui.view.algebra.compositefocus.AVFocusContributorFactory;
import org.geogebra.web.full.main.AppWFull;
import org.geogebra.web.html5.gui.BaseWidgetFactory;
import org.geogebra.web.html5.gui.accessibility.HasFocus;
import org.geogebra.web.html5.gui.inputfield.AutoCompleteW;
import org.geogebra.web.html5.gui.tooltip.ComponentSnackbar;
import org.geogebra.web.html5.gui.tooltip.ToolTip;
import org.geogebra.web.html5.gui.util.AriaHelper;
import org.geogebra.web.html5.gui.util.CancelEventTimer;
import org.geogebra.web.html5.gui.util.ClickStartHandler;
import org.geogebra.web.html5.gui.util.Dom;
import org.geogebra.web.html5.gui.util.LayoutUtilW;
import org.geogebra.web.html5.gui.util.LongTouchManager;
import org.geogebra.web.html5.gui.util.MathKeyboardListener;
import org.geogebra.web.html5.gui.util.NoDragImage;
import org.geogebra.web.html5.gui.zoompanel.FocusableWidget;
import org.geogebra.web.html5.main.DrawEquationW;
import org.geogebra.web.html5.util.CopyPasteW;
import org.geogebra.web.html5.util.DataTest;
import org.geogebra.web.html5.util.HasDataTest;
import org.gwtproject.canvas.client.Canvas;
import org.gwtproject.dom.client.BrowserEvents;
import org.gwtproject.dom.client.Element;
import org.gwtproject.dom.style.shared.Unit;
import org.gwtproject.event.dom.client.DragStartEvent;
import org.gwtproject.user.client.DOM;
import org.gwtproject.user.client.ui.FlowPanel;
import org.gwtproject.user.client.ui.Image;
import org.gwtproject.user.client.ui.Label;
import org.gwtproject.user.client.ui.RequiresResize;
import org.gwtproject.user.client.ui.TreeItem;
import org.gwtproject.user.client.ui.Widget;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.himamis.retex.renderer.web.graphics.Graphics2DW;

import elemental2.dom.KeyboardEvent;
import elemental2.dom.ScrollIntoViewOptions;
import jsinterop.base.Js;

/**
 * main -&gt; marblePanel content controls
 *
 * <p>content -&gt; (definitionValuePanel | latexItem | canvas) ariaLabel
 *
 * <p>definitionValuePanel -&gt; STRING | (definitionPanel outputPanel)
 *
 * <p>outputPanel -&gt; valuePanel
 *
 * <p>definitionPanel -&gt; canvas | STRING
 */
public abstract class RadioTreeItem extends AVTreeItem
		implements MathKeyboardListener,
				AutoCompleteW,
				RequiresResize,
				HasHelpButton,
				SetLabels,
				SyntaxTooltipUpdater,
				HasDataTest {

	private static final int DEFINITION_ROW_EDIT_MARGIN = 5;
	private static final int MARGIN_RESIZE = 50;

	protected static final int LATEX_MAX_EDIT_LENGTH = 1500;
	private static final String CUSTOM_SCROLLBAR = "customScrollbar";

	Boolean stylebarShown;
	/** Help popup */
	protected InputBarHelpPopup helpPopup;
	/** label "Input..." */
	protected Label dummyLabel;

	/**
	 * The main widget of the tree item containing all others
	 */
	protected FlowPanel main;

	/** Item content after marble */
	final FocusableFlowPanel content;

	/** Item controls like delete, play, etc */
	protected ItemControls controls;

	protected Canvas canvas;
	private Graphics2DW canvasGraphics;

	String commandError;

	protected String errorMessage;

	protected String lastInput;

	protected GeoElement geo = null;
	protected Kernel kernel;
	protected AppWFull app;
	private final AlgebraViewW av;
	protected boolean latex = false;

	protected FlowPanel latexItem;
	private final FlowPanel definitionValuePanel;

	private boolean needsUpdate;

	/**
	 * this panel contains the marble (radio) button
	 */
	protected AlgebraItemHeader marblePanel;

	protected FlowPanel definitionPanel;

	protected AlgebraOutputPanel outputPanel;

	protected Localization loc;

	protected final LatexTreeItemController controller;

	String lastTeX;

	private boolean selectedItem = false;

	protected boolean first = false;
	protected String ariaPreview;
	InputItemControl inputControl;
	protected ToastController toastController;
	protected final SyntaxController syntaxController;
	private int index;
	private AlgebraOutputFormatButton symbolicButton;
	private @Nullable FocusableCompositeW compositeFocus = null;
	private @Nullable AVCompositeFocusAssembler compositeFocusAssembler;

	class FocusableFlowPanel extends FlowPanel implements HasFocus {

		@Override
		public void focus() {
			requestFocus();
		}
	}

	/**
	 * Mark this for update on next repaint.
	 */
	public void updateOnNextRepaint() {
		needsUpdate = true;
	}

	/**
	 * Minimal constructor
	 * @param kernel Kernel
	 * @param av AlgebraView
	 */
	public RadioTreeItem(Kernel kernel, AlgebraViewW av) {
		super();
		this.kernel = kernel;
		app = (AppWFull) kernel.getApplication();
		loc = app.getLocalization();
		this.av = av;
		main = new FlowPanel();
		content = new FocusableFlowPanel();
		definitionValuePanel = new FlowPanel();
		makeFocusable(definitionValuePanel.getElement());
		inputControl = createInputControl();
		toastController = new ToastController(app, this::getBounds);
		syntaxController = new SyntaxController();
		syntaxController.setUpdater(this);
		setWidget(main);
		controller = createController();
		controller.cancelOnScroll(content);

		getController().setLongTouchManager(LongTouchManager.getInstance());
		setDraggable();
		Dom.addEventListener(getElement(), BrowserEvents.KEYUP, event -> {
			KeyboardEvent e = (KeyboardEvent) event;
			if ("c".equals(e.key) && (e.metaKey || e.ctrlKey) && compositeFocus != null) {
				FocusablePartW part = compositeFocus.getSelectedPart();
				if (part != null) {
					CopyPasteW.writeToExternalClipboardWithFallback(part.getAccessibleLabel(), null);
				}
			}
		});
	}

	private Rectangle getBounds() {
		int leftAVCell =
				(int) (marblePanel.getAbsoluteLeft() - app.getAbsLeft() + marblePanel.getOffsetWidth());
		int topAVCell = (int) (marblePanel.getAbsoluteTop() - app.getAbsTop());
		int bottomAVCell = topAVCell + marblePanel.getOffsetHeight();
		int width = getItemWidth() - marblePanel.getOffsetWidth();
		return new Rectangle(leftAVCell, leftAVCell + width, topAVCell, bottomAVCell);
	}

	private InputItemControl createInputControl() {
		return new InputMoreControl(this);
	}

	/**
	 * Handle context menu's delete action
	 */
	public void onClear() {
		setText("");
		addDummyLabel();
	}

	/**
	 * Creates a new RadioTreeItem for displaying/editing an existing GeoElement
	 * @param geo0 the existing GeoElement to display/edit
	 */
	public RadioTreeItem(final GeoElement geo0) {
		this(geo0.getKernel(), (AlgebraViewW) geo0.getApp().getAlgebraView());
		geo = geo0;
	}

	protected void buildGui() {
		addMarble();

		getDefinitionValuePanel().addStyleName("avPlainText");
		getElement().getStyle().setColor("black");

		updateFont(getDefinitionValuePanel());

		styleContent();

		addControls();

		content.add(getDefinitionValuePanel());
		doUpdate();
		// if enabled, render with LaTeX
		String ltx = getLatexString(null, true);
		if (ltx != null) {
			if (getAV().isLaTeXLoaded()) {
				doUpdate();
			} else {
				setNeedsUpdate(true);
				av.repaintView();
			}
		}
		addAVEXWidget(content);
		if (app.isUnbundled() && geo.getParentAlgorithm() instanceof AlgoPointOnPath) {
			getWidget().getElement().getStyle().setProperty("minHeight", 72, Unit.PX);
		}
		updateDataTest();
		createCompositeFocus(app.getAccessibilityManager());
		rebuildCompositeFocus();
	}

	protected void createCompositeFocus(AccessibilityManagerInterface am) {
		compositeFocus = new FocusableCompositeW(am, this::getAsBoolean);
		compositeFocus.addEnterCompositeHandler(() -> av.setSelectedItem(this));
		compositeFocusAssembler = new AVCompositeFocusAssembler(compositeFocus, am);
		registerCompositeFocus();
	}

	protected RadioTreeItemFocusAccess createFocusAccess() {
		return new RadioTreeItemFocusAccess(this);
	}

	protected void addMarble() {
		main.addStyleName("elem");

		marblePanel = app.getCurrentActivity()
				.createAVItemHeader(this, getAV().isInputActive() || getGeo() == null);
		setIndexLast();
		updateDataTest();
		main.add(marblePanel);
	}

	protected void resetItemHeader() {
		if (marblePanel != null) {
			marblePanel.asWidget().removeFromParent();
		}
		marblePanel = app.getCurrentActivity().createAVItemHeader(this, true);
		main.insert(marblePanel, 0);
	}

	/**
	 * Update index in the header for the last item of AV
	 */
	protected void setIndexLast() {
		index = getAV().getItemCount();
		if (marblePanel != null) {
			marblePanel.setIndex(index);
		}
	}

	protected void styleContent() {
		content.addStyleName("elemText");
	}

	protected void createControls() {
		controls = new ItemControls(this);
	}

	protected void addControls() {
		if (controls != null) {
			return;
		}
		createControls();

		main.add(controls);
		controls.setVisible(true);
	}

	protected final String getLatexString(Integer limit, boolean output) {
		return AlgebraItem.getContentString(geo, limit, output, StringTemplate.latexTemplate);
	}

	private void rebuildContent() {
		if (!buildPlainTextSimple()) {
			buildItemContent();
		} else {
			content.addStyleName(CUSTOM_SCROLLBAR);
			content.addStyleName("singleRow");
			if (content.getWidgetCount() != 1) {
				// extra content shown (eg. arrow) => rebuild
				rebuildPlaintextContent();
			}
		}
	}

	private boolean buildPlainTextSimple() {
		return AlgebraItem.buildPlainTextItemSimple(
				geo, new DOMIndexHTMLBuilder(getDefinitionValuePanel(), app));
	}

	protected void createDVPanels() {
		if (definitionPanel == null) {
			definitionPanel = new FlowPanel();
			controller.cancelOnScroll(definitionPanel);
		}

		if (outputPanel == null) {
			outputPanel = new AlgebraOutputPanel();
			controller.cancelOnScroll(outputPanel.getValuePanel());
			outputPanel.addStyleName("avOutput");
		}
	}

	private boolean isLatexTrivial() {
		if (!latex) {
			return false;
		}

		String text = getTextForEditing(false, StringTemplate.latexTemplate);
		String[] eq = text.split("=");
		if (eq.length < 2) {
			return false;
		}
		String leftSide = eq[0].trim();
		String rightSide =
				eq[1].replaceFirst("\\\\left", "").replaceFirst("\\\\right", "").replaceAll(" ", "");

		return leftSide.equals(rightSide);
	}

	private boolean updateDefinitionPanel() {
		if (lastInput != null) {
			definitionFromTeX(lastTeX);
		} else if (latex || AlgebraItem.evaluatesToFraction(geo)) {
			String text = getTextForEditing(false, StringTemplate.numericLatex);
			definitionFromTeX(text);
		} else if (geo != null) {
			resetCanvas();
			Label plainDefinitionContent = new Label();
			definitionPanel.clear();
			// intermediate DIV needed so that parent's color used for scrollbar does not hide text
			definitionPanel.add(plainDefinitionContent);
			IndexHTMLBuilder sb = new DOMIndexHTMLBuilder(plainDefinitionContent, app);
			if (isAlgebraStyle(AlgebraStyle.DESCRIPTION)) {
				if (AlgebraItem.needsPacking(geo)) {
					IndexHTMLBuilder.convertIndicesToHTML(
							geo.getDefinitionDescription(StringTemplate.defaultTemplate), sb);
				} else {
					geo.addLabelTextOrHTML(geo.getDefinitionDescription(StringTemplate.defaultTemplate), sb);
				}
			} else {
				AlgebraItem.buildDefinitionString(geo, sb, StringTemplate.defaultTemplate);
			}
		}
		return true;
	}

	private void definitionFromTeX(String text) {
		definitionPanel.clear();

		latexToCanvas(text);
		if (canvas != null) {
			canvas.addStyleName("canvasDef");
			definitionPanel.add(canvas);
		}
	}

	protected boolean updateValuePanel(String text) {
		return updateValuePanel(text, geo);
	}

	protected boolean updateValuePanel(String text, GeoElement geoElement) {
		if (outputPanel == null) {
			return false;
		}
		boolean ret = outputPanel.updateValuePanel(geoElement, text, latex, getFontSize());
		if (geoElement != null && shouldShowOutputButton(geoElement)) {
			addControls();
			createOutputButtonIfNeeded();
			AlgebraOutputPanel.updateOutputPanelButton(
					symbolicButton,
					controls,
					geoElement,
					isEngineeringNotationEnabled(),
					getAlgebraOutputFormatFilters());

		} else if (controls != null) {
			AlgebraOutputPanel.removeSymbolicButton(controls);
			rebuildCompositeFocus();
		}
		return ret;
	}

	private boolean shouldShowOutputButton(GeoElement geo) {
		return AlgebraOutputFormat.getNextFormat(
						geo, isEngineeringNotationEnabled(), getAlgebraOutputFormatFilters())
				!= null;
	}

	private boolean isEngineeringNotationEnabled() {
		return app.getSettings().getAlgebra().isEngineeringNotationEnabled();
	}

	private Set<AlgebraOutputFormatFilter> getAlgebraOutputFormatFilters() {
		return app.getSettings().getAlgebra().getAlgebraOutputFormatFilters();
	}

	private void createOutputButtonIfNeeded() {
		symbolicButton = AlgebraOutputPanel.getSymbolicButtonIfExists(controls);
		if (symbolicButton == null) {
			symbolicButton = AlgebraOutputPanel.createOutputFormatButton(
					geo,
					isEngineeringNotationEnabled(),
					app.getSettings().getAlgebra().getAlgebraOutputFormatFilters());
		}
		Dom.toggleClass(symbolicButton, "hasOutputRow", AlgebraItem.hasDefinitionAndValueMode(geo));

		rebuildCompositeFocus();
	}

	private void buildItemContent() {
		if (mayNeedOutput()) {
			if (controller.isEditing() || geo == null) {
				return;
			}
			if (shouldBuildItemWithTwoRows()) {
				buildItemWithTwoRows();
				updateItemColor();
			} else {
				buildItemWithSingleRow();
			}
		} else {
			buildItemWithSingleRow();
		}
	}

	/**
	 * Determines whether the algebra view item should be built in a two row (input, output) format.
	 * @return {@code true} if a two row version should be built, {@code false} if a single row version should be built
	 */
	public boolean shouldBuildItemWithTwoRows() {
		return (AlgebraItem.shouldShowBothRows(geo, app.getSettings().getAlgebra())
						&& !isLatexTrivial())
				|| lastTeX != null;
	}

	private void buildItemWithTwoRows() {
		createDVPanels();
		String text = getLatexString(null, false);
		latex = text != null;
		if (latex) {
			definitionPanel.addStyleName("avDefinition");
		} else {
			definitionPanel.addStyleName("avDefinitionPlain");
		}
		definitionPanel.addStyleName(CUSTOM_SCROLLBAR);

		content.clear();
		if (updateDefinitionPanel()) {
			definitionValuePanel.clear();
			definitionValuePanel.add(definitionPanel);
		}

		if (updateOutputValuePanel()) {
			outputPanel.addValuePanel();
			definitionValuePanel.add(outputPanel);
			AriaHelper.setLabel(outputPanel.getValuePanel(), geo.getAuralExpression());
		}

		content.add(definitionValuePanel);
	}

	private void clearPreview() {
		content.removeStyleName("avPreview");
		content.addStyleName("noPreview");
		if (outputPanel == null) {
			return;
		}
		ariaPreview = null;
		outputPanel.reset();
		if (isInputTreeItem()) {
			definitionValuePanel.removeFromParent();
		}
	}

	/**
	 * Clear preview and suggestions.
	 */
	public void clearPreviewAndSuggestions() {
		clearPreview();
		clearUndefinedVariables();
	}

	/**
	 * @param previewGeo
	 *            preview from input bar
	 */
	public void previewValue(GeoElement previewGeo) {

		if (previewGeo.getDescriptionMode() == DescriptionMode.DEFINITION
				|| getController().isInputAsText()
				|| !previewGeo.isAllowedToShowValue()) {
			clearPreview();

		} else if (isInputTreeItem()) {
			content.removeStyleName("noPreview");
			content.addStyleName("avPreview");

			updateSymbolicMode(previewGeo);
			ariaPreview = previewGeo.getAuralExpression();

			createDVPanels();
			content.addStyleName("avPreview");
			definitionValuePanel.clear();
			definitionValuePanel.add(outputPanel);
			outputPanel.reset();

			showPreview(previewGeo);
			outputPanel.addEqualSignPrefix();
			outputPanel.addValuePanel();

			if (content.getWidgetIndex(definitionValuePanel) == -1) {
				content.add(definitionValuePanel);
			}
		} else {
			if (updateOutputValuePanel(previewGeo)) {
				outputPanel.addValuePanel();
			}
		}
		clearUndefinedVariables();
	}

	protected void showPreview(GeoElement previewGeo) {
		String text = previewGeo.getAlgebraDescriptionForPreviewOutput();
		outputPanel.showLaTeXValue(text, previewGeo, getFontSize());
	}

	protected boolean updateOutputValuePanel() {
		return updateOutputValuePanel(geo);
	}

	protected boolean updateOutputValuePanel(GeoElement geoElement) {
		initIfRationazableFraction(geoElement);
		return updateValuePanel(
				geoElement.getLaTeXDescriptionRHS(true, app.getConfig().getOutputStringTemplate()),
				geoElement);
	}

	private void initIfRationazableFraction(GeoElement geoElement) {
		if (geoElement.isGeoNumeric() && geoElement.getDefinition() != null) {
			geoElement.getDefinition().isRationalizableFraction();
		}
	}

	private void updateSymbolicMode(GeoElement geoElement) {
		if (geoElement instanceof HasSymbolicMode) {
			((HasSymbolicMode) geoElement).initSymbolicMode();
		}
		geoElement.updateRepaint();
	}

	private void buildItemWithSingleRow() {
		resetOutputPanel();
		// LaTeX
		String text = getLatexString(
				LATEX_MAX_EDIT_LENGTH, geo.getDescriptionMode() != DescriptionMode.DEFINITION);
		latex = text != null;
		content.addStyleName("singleRow");
		content.addStyleName(CUSTOM_SCROLLBAR);
		if (latex) {
			if (isInputTreeItem()) {
				text = geo.getLaTeXAlgebraDescription(true, StringTemplate.latexTemplate);
			}

			latexToCanvas(text);
			content.clear();
			content.add(canvas);
		} else {
			resetCanvas();
			if (!buildPlainTextSimple()) {
				geo.getAlgebraDescriptionTextOrHTMLDefault(
						new DOMIndexHTMLBuilder(getDefinitionValuePanel(), app));
			}
			updateItemColor();
			rebuildPlaintextContent();
		}
		AlgebraOutputPanel.removeSymbolicButton(controls);
	}

	private void rebuildPlaintextContent() {
		content.clear();
		content.add(definitionValuePanel);
		if (geo == null) {
			return;
		}
		if (geo.getParentAlgorithm() != null
				&& geo.getParentAlgorithm().getOutput(0) != geo
				&& mayNeedOutput()) {
			content.addStyleName("additionalRow");
			updateFont(content);
			Image arrow = new NoDragImage(MaterialDesignResources.INSTANCE.equal_sign_white(), 24, 24);
			arrow.setStyleName("arrowOutputImg");
			content.insert(arrow, 0);
		}
	}

	protected void updateFont(Widget w) {
		w.getElement().getStyle().setFontSize(app.getFontSize(), Unit.PX);
	}

	protected void styleContentPanel() {
		controls.updateAnimPanel();
	}

	/**
	 * @param first
	 *            whether this item is first in AV
	 */
	public void setFirst(boolean first) {
		this.first = first;
		updateButtonPanelPosition();
	}

	/**
	 * Update this item if it was invalidated; update selection
	 */
	public void repaint() {
		if (isNeedsUpdate()) {
			doUpdate();
		}
		// highlight only
		boolean selected = geo.doHighlighting() || av.getActiveTreeItem() == this;

		setSelected(selected);

		// select only if it is in selection really.
		selectItem(selected);
	}

	/**
	 * @return whether an item is being edited
	 */
	public boolean commonEditingCheck() {
		return av.isEditItem() || controller.isEditing() || isInputTreeItem() || geo == null;
	}

	protected void doUpdateEnsureNoEditor() {
		doUpdate();
		if (!latex) {
			rebuildPlaintextContent();
		}
	}

	protected void updateTextItems() {
		// check for new LaTeX
		boolean latexAfterEdit = false;

		if (!mayNeedOutput() && outputPanel != null) {
			content.remove(outputPanel);
		}
		if (isAlgebraStyle(AlgebraStyle.VALUE)
				|| isAlgebraStyle(AlgebraStyle.DEFINITION_AND_VALUE)
				|| (geo != null && geo.getParentAlgorithm() instanceof AlgoFractionText)) {
			String text = "";
			if (geo != null) {
				text = getLatexString(LATEX_MAX_EDIT_LENGTH, true);
				latexAfterEdit = text != null;
			} else {
				latexAfterEdit = true;
			}

			if (latex && latexAfterEdit) {
				// Both original and edited text is LaTeX
				if (isInputTreeItem() && geo != null) {
					text = geo.getLaTeXAlgebraDescription(true, StringTemplate.latexTemplate);
				}
				updateLaTeX(text);

			} else if (latexAfterEdit) {
				// Edited text is latex now, but the original is not.
				renderLatex(text, getDefinitionValuePanel(), isInputTreeItem());
				latex = true;
			}

		} else if (geo == null) {
			return;
		}
		// edited text is plain
		if (!latexAfterEdit) {

			rebuildContent();
			if (latex) {
				// original text was latex.
				updateItemColor();
				content.clear();
				content.add(definitionValuePanel);
				latex = false;
			}
		}
	}

	private void updateItemColor() {
		if (isAlgebraStyle(AlgebraStyle.DEFINITION_AND_VALUE) && definitionPanel != null) {
			definitionPanel.getElement().getStyle().setColor("black");
		}
	}

	private void latexToCanvas(String text) {
		if (canvasGraphics != null) {
			canvasGraphics.cancelCallbacks();
		}
		canvas = DrawEquationW.makeCleanCanvas(canvas);
		canvasGraphics = ((DrawEquationW) app.getDrawEquation())
				.paintOnCleanCanvas(
						text, canvas, getFontSize(), GColor.BLACK, DrawEquationW.needsSerif(geo));
	}

	private void updateLaTeX(String text) {
		if (!isAlgebraStyle(AlgebraStyle.DEFINITION_AND_VALUE)) {
			content.clear();
			latexToCanvas(text);
			content.add(canvas);
			content.addStyleName(CUSTOM_SCROLLBAR);
			content.addStyleName("singleRow");
		}
	}

	/**
	 * @param width
	 *            item width
	 */
	public void setItemWidth(int width) {
		onResize();
	}

	protected void replaceToCanvas(String text, Widget old) {
		updateLaTeX(text);
		LayoutUtilW.replace(content, canvas, old);
	}

	/**
	 * @return size for JLM texts. Due to different fonts we need a bit more
	 *         than app.getFontSize(), but +3 looked a bit too big
	 */
	protected int getFontSize() {
		return app.getFontSize() + 1;
	}

	/**
	 * Switches to edit mode
	 *
	 * @param substituteNumbers
	 *            whether value should be used
	 * @return whether it was successful
	 */
	public boolean enterEditMode(boolean substituteNumbers) {
		content.addStyleName("scrollableTextBox");
		if (isInputTreeItem()) {
			setItemWidth(getAV().getAlgebraDockPanel().getInnerWidth());
		}

		if (controller.isEditing()) {
			return true;
		}

		if (controls != null) {
			controls.update();
		}

		controller.setEditing(true);
		insertHelpToggle();

		if (!onEditStart()) {
			return false;
		}
		// store the initial input when activated through keyboard
		controller.storeInitialInput();
		getLatexController().dispatchEditEvent(EventType.EDITOR_START);
		if (controls != null) {
			controls.setVisible(true);
			updateButtonPanelPosition();
		}

		return true;
	}

	protected String getTextForEditing(boolean substituteNumbers, StringTemplate tpl) {
		if (AlgebraItem.needsPacking(geo)) {
			return geo.getLaTeXDescriptionRHS(substituteNumbers, tpl);
		} else if (!geo.isAlgebraLabelVisible()) {
			return geo.getDefinition(tpl);
		}
		return geo.getLaTeXAlgebraDescriptionWithFallback(
				substituteNumbers || AlgebraItem.isSimpleNumber(geo), tpl, true);
	}

	private boolean isAlgebraStyle(AlgebraStyle algebraStyle) {
		return app.getAlgebraStyle() == algebraStyle;
	}

	protected boolean mayNeedOutput() {
		return isAlgebraStyle(AlgebraStyle.DEFINITION_AND_VALUE)
				|| isAlgebraStyle(AlgebraStyle.DESCRIPTION);
	}

	private static boolean isMoveablePoint(GeoElement point) {
		return (point.isPointInRegion() || point.isPointOnPath()) && point.isPointerChangeable();
	}

	/**
	 * Remove style for scrollable item
	 */
	public void styleEditor() {
		if (!isInputTreeItem()) {
			content.removeStyleName("scrollableTextBox");
		}
	}

	/**
	 * Update the UI for empty input element
	 */
	public void updateUIforInput() {
		content.addStyleName("scrollableTextBox");
		setIndexLast();
	}

	/**
	 * @param rawInput editor content, kept for correction if the input is rejected
	 * @param evalInput input to evaluate (e.g. without trailing operator)
	 * @param callback callback, only called if the input was accepted
	 * @return false if the input was rejected and is kept for correction; true otherwise
	 */
	public final boolean stopEditing(
			final String rawInput, final String evalInput, final AsyncOperation<GeoElementND> callback) {
		lastTeX = null;
		lastInput = null;
		onStopEdit();
		styleEditor();

		showStyleBarIfNeeded();
		kernel.getInputPreviewHelper().removePreview();
		removeCloseButton();
		controller.setEditing(false);

		av.cancelEditItem();
		getAV().setLaTeXLoaded();

		inputControl.ensureControlVisibility();
		if (compositeFocus != null) {
			compositeFocus.blur();
		}

		if (!StringUtil.empty(rawInput)) {
			String newValue = isTextItem() ? "\"" + rawInput + "\"" : evalInput;
			final boolean wasLaTeX = geo instanceof GeoText && ((GeoText) geo).isLaTeX();
			if (geo != null) {
				boolean redefine = !isMoveablePoint(geo);
				this.lastInput = rawInput;
				this.lastTeX = getEditorLatex();
				if (this.lastTeX == null) {
					this.lastInput = null;
				}

				final boolean[] accepted = {false};
				EvalInfo info = EvalInfoFactory.getEvalInfoForRedefinition(kernel, geo, redefine);
				kernel
						.getAlgebraProcessor()
						.changeGeoElementNoExceptionHandling(
								geo,
								newValue,
								info,
								true,
								geo2 -> {
									if (geo2 == null) {
										return;
									}
									accepted[0] = true;
									geo = geo2.toGeoElement();
									lastTeX = null;
									lastInput = null;
									if (geo instanceof GeoText && wasLaTeX && geo.isIndependent()) {
										((GeoText) geo).setLaTeX(true, false);
									}
									if (marblePanel != null) {
										marblePanel.updateIcons(false);
									}
									updateAfterRedefine(true);
									if (callback != null) {
										callback.callback(geo2);
									}
								},
								getErrorHandler(true, false, false));
				return accepted[0];
			}
		} else {
			if (isAlgebraStyle(AlgebraStyle.DEFINITION_AND_VALUE)) {
				doUpdateEnsureNoEditor();
			}
		}

		// empty new value -- consider success to make sure focus goes away
		updateAfterRedefine(rawInput == null);
		return true;
	}

	protected void showStyleBarIfNeeded() {
		if (!app.isUnbundled() && stylebarShown != null) {
			getAlgebraDockPanel().showStyleBarPanel(stylebarShown);
			stylebarShown = null;
		}
	}

	/**
	 * @param success
	 *            whether redefinition was successful
	 */
	protected void doUpdateAfterRedefine(boolean success) {
		if (latexItem == null) {
			return;
		}
		if (!this.isInputTreeItem()
				&& canvas != null
				&& content.getElement().isOrHasChild(latexItem.getElement())) {
			if (geo != null) {
				LayoutUtilW.replace(content, canvas, latexItem);
			}
		}

		if (!latex
				&& !this.isInputTreeItem()
				&& getDefinitionValuePanel() != null
				&& content.getElement().isOrHasChild(latexItem.getElement())) {
			LayoutUtilW.replace(content, getDefinitionValuePanel(), latexItem);
		}
		// maybe it's possible to enter something which is non-LaTeX
		if (success) {
			doUpdateEnsureNoEditor();
		}
	}

	protected boolean typeChanged() {
		if (geo == null) {
			return false;
		}
		return (isSliderItem() != getItemFactory().matchSlider(geo) && !isLinearNotationItem())
				|| (isCheckBoxItem() != ItemFactory.matchCheckbox(geo))
				|| (isLinearNotationItem() != ItemFactory.matchLinearNotation(geo));
	}

	/**
	 * @return AV item factory
	 */
	protected ItemFactory getItemFactory() {
		return getAV().getItemFactory();
	}

	protected void clearErrorLabel() {
		commandError = null;
		errorMessage = null;
	}

	/**
	 * @param valid
	 *            whether this is for valid string (false = last valid substring
	 *            used)
	 * @param allowSliders
	 *            whether to allow sliders at all
	 * @param withSliders
	 *            whether to allow slider creation without asking
	 * @return error handler
	 */
	protected final ErrorHandler getErrorHandler(
			final boolean valid, final boolean allowSliders, final boolean withSliders) {
		clearErrorLabel();
		return app.getCurrentActivity().createAVErrorHandler(this, valid, allowSliders, withSliders);
	}

	/**
	 * Mark geo as erroneous; show warning icon. The element itself stays unchanged.
	 */
	protected void saveError() {
		if (geo != null) {
			updateIcons(true);
		}
	}

	/**
	 * Show error in a popup
	 *
	 * @return whether there is error to be shown
	 */
	boolean showCurrentError() {
		if (commandError != null) {
			Element snackbar = DOM.getElementById("snackbarID");
			if (snackbar == null) {
				app.getToolTipManager().setBlockToolTip(false);
				ToolTip toolTip = new ToolTip(
						errorMessage,
						null,
						"Help",
						app.getGuiManager().getHelpURL(ManualPage.COMMAND, commandError),
						ToolTip.Role.ALERT);
				app.getToolTipManager()
						.showBottomInfoToolTip(toolTip, app, ComponentSnackbar.DEFAULT_TOOLTIP_DURATION);
				app.getToolTipManager().setBlockToolTip(true);
			}
			return true;
		}

		if (errorMessage != null) {
			if (app.isUnbundled()
					&& app.getConfig().getVersion() == GeoGebraConstants.Version.SCIENTIFIC) {
				return false;
			}
			app.getToolTipManager().showBottomMessage(errorMessage, app, ToolTip.Role.ALERT);
			return true;
		}
		return false;
	}

	void hideCurrentError() {
		app.getToolTipManager().hideTooltip();
	}

	/**
	 * @param show
	 *            whether to show input help
	 */
	public void setShowInputHelpPanel(boolean show) {
		if (show) {
			if (!av.isEditItem()) {
				ensureEditing();
			}

			removeDummy();

			if (isInputTreeItem()) {
				getController().setFocus(true);
			}
			InputBarHelpPanelW helpPanel = app.getGuiManager().getInputHelpPanel();

			if (helpPopup == null) {
				helpPopup = new InputBarHelpPopup(this.app, this, "helpPopupAV");
				helpPopup.addAutoHidePartner(this.getElement());
				helpPopup.addCloseHandler(event -> focusAfterHelpClosed());
			} else if (helpPopup.getWidget() == null) {
				helpPanel = app.getGuiManager().getInputHelpPanel();
				helpPopup.add(helpPanel);
			}

			updateHelpPosition(helpPanel);

		} else if (helpPopup != null) {
			helpPopup.hide();
		}
	}

	boolean styleBarCanHide() {
		if (app.isUnbundled() || !getAlgebraDockPanel().isStyleBarPanelShown()) {
			return false;
		}
		int itemTop = this.isInputTreeItem()
				? main.getElement().getAbsoluteTop()
				: getElement().getAbsoluteTop();
		return itemTop - getAlgebraDockPanel().getAbsoluteTop() < 35;
	}

	/**
	 * @return width in case editor is open
	 */
	protected int getWidthForEdit() {
		if (definitionPanel != null && definitionPanel.getOffsetWidth() > 0) {
			return marblePanel.getOffsetWidth()
					+ definitionPanel.getOffsetWidth()
					+ controls.getOffsetWidth()
					+ DEFINITION_ROW_EDIT_MARGIN
					+ MARGIN_RESIZE;
		} else if (geo != null) {
			return content.getOffsetWidth();
		} else {
			return 0;
		}
	}

	public FlowPanel getContent() {
		return this.content;
	}

	/**
	 * Update position of buttons
	 */
	protected void updateButtonPanelPosition() {
		if (controls == null) {
			return;
		}

		controls.reposition();
	}

	/**
	 * @return algebra view
	 */
	protected AlgebraViewW getAV() {
		return av;
	}

	/**
	 * @return corresponding construction element
	 */
	public GeoElement getGeo() {
		return geo;
	}

	/**
	 * Scroll into view.
	 */
	public void scrollIntoView() {
		elemental2.dom.Element element = Js.uncheckedCast(getElement());
		ScrollIntoViewOptions options = ScrollIntoViewOptions.create();
		options.setBlock("nearest");
		options.setInline("start");
		element.scrollIntoView(options);
	}

	/**
	 * Remove the controls.
	 */
	public void removeCloseButton() {
		if (controls != null) {
			controls.setVisible(false);
		}
	}

	protected void addAVEXWidget(Widget w) {
		main.add(w);
	}

	/**
	 * Make this draggable. Works with mouse only.
	 */
	public void setDraggable() {
		Widget draggableContent = main;
		getElement().setAttribute("position", "absolute");
		draggableContent.getElement().setDraggable(Element.DRAGGABLE_TRUE);

		draggableContent.addDomHandler(
				event -> {
					event.setData("text", geo.getLabelSimple());
					event.getDataTransfer().setDragImage(getElement(), 10, 10);
					getAV().dragStart(geo);
				},
				DragStartEvent.getType());
	}

	@Override
	public AppWFull getApplication() {
		return app;
	}

	@Override
	public void ensureEditing() {
		setFocusedStyle(true, false);
		if (!controller.isEditing()) {
			enterEditMode(geo == null || isMoveablePoint(geo));

			if (av != null && getAV().isNodeTableEmpty()) {
				updateGUIFocus(false);
			}
		}
	}

	/**
	 * Make sure this is ready to be focused (hidden textarea in DOM, editing flag set).
	 */
	public void ensureFocusable() {
		if (!latexItem.isAttached()) {
			prepareLaTeX();
			getMathField().setEnabled(true);
		}
		getController().setEditing(true);
	}

	@Override
	public void requestFocus() {
		// TODO Auto-generated method stub
	}

	@Override
	public void onResize() {
		updateButtonPanelPosition();
	}

	/**
	 * @param selected
	 *            whether this ite is selected
	 */
	public void selectItem(boolean selected) {
		if (controls != null) {
			controls.show();
		}

		if (selectedItem == selected) {
			return;
		}
		selectedItem = selected;
		setStyleName("avSelectedRow", selected);
		boolean isKeyboardSelected = !app.getSelectionManager().hasPointerFocus();
		Dom.toggleClass(this, "keyboardFocus", selected && isKeyboardSelected);
		if (isKeyboardSelected) {
			scrollIntoView();
		}
	}

	@Override
	public Widget asWidget() {
		return main.asWidget();
	}

	/**
	 * cast method with no 'instanceof' check.
	 *
	 * @param item
	 *            TreeItem to be cast
	 * @return Cast item to RadioTreeItem
	 */
	public static RadioTreeItem as(TreeItem item) {
		return (RadioTreeItem) item;
	}

	protected AlgebraPanelInterface getAlgebraDockPanel() {
		return (AlgebraPanelInterface)
				app.getGuiManager().getLayout().getDockManager().getPanel(App.VIEW_ALGEBRA);
	}

	protected AlgebraPanelInterface getToolbarDockPanel() {
		return (AlgebraPanelInterface)
				app.getGuiManager().getLayout().getDockManager().getPanel(App.VIEW_ALGEBRA);
	}

	/**
	 * @return panel containing either input + output panel
	 * or just a plain text representation of the element
	 */
	public FlowPanel getDefinitionValuePanel() {
		return definitionValuePanel;
	}

	private boolean isNeedsUpdate() {
		return needsUpdate;
	}

	/**
	 * Mark the item as (in)valid.
	 *
	 * @param needsUpdate
	 *            whether update is needed
	 */
	public void setNeedsUpdate(boolean needsUpdate) {
		this.needsUpdate = needsUpdate;
	}

	protected boolean hasMarblePanel() {
		return marblePanel != null;
	}

	/**
	 * Remove the main panel from parent
	 */
	public void removeFromParent() {
		main.removeFromParent();
	}

	@Override
	public AlgebraItemHeader getHelpToggle() {
		return this.marblePanel;
	}

	protected void updateIcons(boolean warning) {
		if (this.marblePanel != null) {
			marblePanel.updateIcons(warning);
		}
	}

	protected void updateHelpPosition(final InputBarHelpPanelW helpPanel) {
		helpPopup.setPopupPositionAndShow((offsetWidth, offsetHeight) -> {
			double scale = app.getGeoGebraElement().getScaleX();
			double renderScale = app.getAppletParameters().getDataParamApp() ? scale : 1;
			helpPopup
					.getElement()
					.getStyle()
					.setProperty(
							"left",
							(marblePanel.getAbsoluteLeft() - app.getAbsLeft() + marblePanel.getOffsetWidth())
											* renderScale
									+ "px");
			int maxOffsetHeight;
			int totalHeight = (int) app.getHeight();
			int toggleButtonTop = (int) ((marblePanel.getAbsoluteTop() - (int) app.getAbsTop()) / scale);
			if (toggleButtonTop < totalHeight / 2) {
				int top = toggleButtonTop + marblePanel.getOffsetHeight();
				maxOffsetHeight = totalHeight - top;
				helpPopup.getElement().getStyle().setProperty("top", top * renderScale + "px");
				helpPopup.getElement().getStyle().setProperty("bottom", "auto");
				helpPopup.removeStyleName("helpPopupAVBottom");
				helpPopup.addStyleName("helpPopupAV");
			} else {
				int minBottom = app.isApplet() ? 0 : 10;
				int bottom = totalHeight - toggleButtonTop;
				maxOffsetHeight = bottom > 0 ? totalHeight - bottom : totalHeight - minBottom;
				helpPopup
						.getElement()
						.getStyle()
						.setProperty("bottom", (bottom > 0 ? bottom : minBottom) * renderScale + "px");
				helpPopup.getElement().getStyle().setProperty("top", "auto");
				helpPopup.removeStyleName("helpPopupAV");
				helpPopup.addStyleName("helpPopupAVBottom");
			}
			helpPanel.updateGUI(maxOffsetHeight);
			helpPopup.show();
		});
	}

	protected final void insertHelpToggle() {
		updateIcons(errorMessage != null);
		if (marblePanel == null) {
			this.addMarble();
		}
		main.insert(marblePanel, 0);
	}

	/**
	 * @return whether input text is empty
	 */
	protected boolean isEmpty() {
		return StringUtil.emptyTrim(getText());
	}

	protected void addDummyLabel() {
		if (dummyLabel == null) {
			dummyLabel = BaseWidgetFactory.INSTANCE.newSecondaryText(
					loc.getMenu("InputLabel") + Unicode.ELLIPSIS, "avDummyLabel");
		}
		clearUndefinedVariables();
		updateFont(dummyLabel);
		if (canvas != null) {
			canvas.setVisible(false);
		}

		content.insert(dummyLabel, 0);
		removeOutput();
		inputControl.hideInputMoreButton();

		if (controls != null) {
			controls.setVisible(true);
		}
		setLatexItemVisible(false);
	}

	private void setLatexItemVisible(boolean b) {
		if (this.latexItem != null) {
			this.latexItem.setVisible(b);
		}
	}

	protected void removeDummy() {
		if (this.dummyLabel != null) {
			dummyLabel.removeFromParent();
		}
		if (canvas != null) {
			canvas.setVisible(true);
		}

		if (isInputTreeItem()) {
			inputControl.addClearButtonIfSupported();
			if (controls != null) {
				controls.setVisible(true);
			}
			adjustStyleBar();
		}
		setLatexItemVisible(true);
	}

	protected void updateEditorFocus(boolean blurtrue) {
		// deselects current selection
		if (app.isUnbundled()) {
			if (controls != null) {
				updateButtonPanelPosition();
			}

			return;
		}

		getAV().setActiveTreeItem(null);

		boolean emptyCase =
				getAV().isNodeTableEmpty() && !this.getAlgebraDockPanel().hasLongStyleBar();

		// update style bar icon look
		if (!app.isUnbundled()) {
			if (emptyCase) {
				getAlgebraDockPanel().showStyleBarPanel(blurtrue);
			} else {
				getAlgebraDockPanel().showStyleBarPanel(true);
			}
		}

		// After changing the stylebar visibility, maybe the small stylebar's
		// position will be changed too
		if (controls != null) {
			updateButtonPanelPosition();
		}
	}

	@Override
	public boolean needsAutofocus() {
		return true;
	}

	@Override
	public boolean hasFocus() {
		return getMathField() != null && getMathField().hasFocus();
	}

	@Override
	public boolean acceptsCommandInserts() {
		return true;
	}

	/**
	 * @return whether this is a slider item
	 */
	public boolean isSliderItem() {
		return false;
	}

	/**
	 * @return whether this is a checkbox item
	 */
	public boolean isCheckBoxItem() {
		return false;
	}

	/**
	 * @return whether this is a text item
	 */
	public boolean isTextItem() {
		return false;
	}

	/**
	 * @return Whether this is a linear notation item
	 */
	public boolean isLinearNotationItem() {
		return false;
	}

	/**
	 * @return controller
	 */
	public LatexTreeItemController getController() {
		return controller;
	}

	/**
	 * Move the controls to fit new size.
	 */
	public void reposition() {
		if (controls != null) {
			controls.reposition();
		}
	}

	/**
	 * @return whether this belongs to an existing geo
	 */
	public boolean hasGeo() {
		return geo != null;
	}

	void adjustStyleBar() {
		if (app.isUnbundled()) {
			return;
		}

		if (styleBarCanHide() && !getAlgebraDockPanel().isStyleBarVisible()) {
			stylebarShown = getAlgebraDockPanel().isStyleBarPanelShown();
			getAlgebraDockPanel().showStyleBarPanel(false);
			if (controls != null) {
				controls.reposition();
			}
		}
	}

	@Override
	public void setError(String error) {
		this.errorMessage = error;

		this.commandError = null;

		if (marblePanel != null) {
			marblePanel.updateIcons(error != null);
			if (!NavigatorUtil.isMobile()) {
				marblePanel.setError(error == null ? "" : error);
			}
		}
	}

	@Override
	public void setCommandError(String command) {
		this.commandError = command;
		if (marblePanel != null) {
			marblePanel.updateIcons(true);
			resetOutputPanel();
		}
	}

	private void resetOutputPanel() {
		if (outputPanel != null) {
			outputPanel.reset();
		}
	}

	/**
	 * Remove output panel
	 */
	public void removeOutput() {
		if (outputPanel != null) {
			outputPanel.removeFromParent();
		}
	}

	protected LatexTreeItemController createController() {
		return new LatexTreeItemController(this);
	}

	/**
	 *
	 * @return The controller as LatexTreeItemController.
	 */
	public LatexTreeItemController getLatexController() {
		return getController();
	}

	/**
	 * @param text0
	 *            new text
	 * @param showKeyboard
	 *            whether to show keyboard
	 */
	protected void renderLatex(String text0, boolean showKeyboard) {
		prepareLaTeX();

		setText(text0);
		getLatexController().initAndShowKeyboard(showKeyboard);
	}

	private void prepareLaTeX() {
		content.clear();

		if (!(latexItem == null || isInputTreeItem() || isSliderItem())) {
			latexItem
					.getElement()
					.getStyle()
					.setProperty("minHeight", getController().getEditHeight() + "px");
		}
		ensureCanvas();
		appendCanvas();

		if (!content.isAttached()) {
			main.add(content);
		}
	}

	private void appendCanvas() {
		if (latexItem == null) {
			latexItem = new FlowPanel();
		}
		latexItem.clear();
		if (canvas != null) {
			latexItem.add(canvas);
		}
		content.add(latexItem);
	}

	/**
	 *
	 * @return if the item has a canvas.
	 */
	public boolean hasCanvas() {
		return canvas != null;
	}

	/**
	 * @return whether canvas was created
	 */
	protected boolean ensureCanvas() {
		if (canvas == null) {
			canvas = Canvas.createIfSupported();
			return true;
		}
		return false;
	}

	@Override
	public void setFocus(boolean focus) {
		if (focus) {
			if (app.isUnbundled()) {
				app.hideMenu();
			}
			removeDummy();

			content.addStyleName("scrollableTextBox");
			if (isInputTreeItem()) {
				MinMaxPanel.closeMinMaxPanel();
				getAV().restoreWidth(true);
				setFocusedStyle(true, !app.getSelectionManager().hasPointerFocus());
			}
		} else {
			if (isInputTreeItem()) {
				setItemWidth(getAV().getFullWidth());
			} else {
				content.removeStyleName("scrollableTextBox");
			}
		}

		if (ensureCanvas()) {
			main.clear();
			main.add(this.marblePanel);

			if (isInputTreeItem()) {
				appendCanvas();
			}
			main.add(content);
			if (controls != null) {
				main.add(controls);
				updateButtonPanelPosition();
			}
		}

		if (focus) {
			preventBlur();
			canvas.setVisible(true);
		} else {
			if (geo == null && errorMessage == null && getText().isEmpty()) {
				addDummyLabel();
			}
		}
		setEditorFocus(focus);

		int kH = (int) app.getAppletFrame().getKeyboardHeight();
		int h = getToolbarDockPanel().getOffsetHeight();
		if (h < kH) {
			app.adjustViews(true, false);
		}
	}

	protected void setEditorFocus(boolean focus) {
		// Needed only for LaTeXTreeItem
	}

	@Override
	public abstract String getText();

	@Override
	public abstract void setText(String text);

	@Override
	public void setLabels() {
		if (dummyLabel != null) {
			dummyLabel.setText(loc.getMenu("InputLabel") + Unicode.ELLIPSIS);
		}
		if (hasMarblePanel()) {
			marblePanel.setLabels();
			marblePanel.updateIcons(errorMessage != null);
		}
		if (controls != null) {
			controls.setLabels();
		}
		updateAriaLabel();
	}

	@Override
	public abstract String getCommand();

	@Override
	public void autocomplete(String text) {
		getLatexController().autocomplete(text);
	}

	protected void focusAfterHelpClosed() {
		getController().setFocus(true);
	}

	/**
	 * Update after a key was typed.
	 */
	public void onKeyTyped() {
		this.removeDummy();
		inputControl.ensureInputMoreMenu();
		// active tree item must be up-to-date so that preview does not appear in a wrong place
		if (geo != null) {
			av.setActiveTreeItem(this);
		}
		updatePreview();
		popupSuggestions();
		onCursorMove();
		updateAriaLabel();
	}

	protected void updateAriaLabel() {
		// Needed only for LaTeXTreeItem
	}

	/**
	 * Cursor listener
	 */
	public void onCursorMove() {
		getMathField().scrollParentHorizontally(latexItem);
	}

	/**
	 * Show suggestions.
	 */
	public void popupSuggestions() {
		int left = getPopupSuggestionLeft();
		int top = (int) (marblePanel.getAbsoluteTop() - app.getAbsTop());
		getInputSuggestions().popupSuggestions(left, top, marblePanel.getOffsetHeight());
	}

	private int getPopupSuggestionLeft() {
		double scaleX = app.getGeoGebraElement().getScaleX();
		return (int) ((marblePanel.getAbsoluteLeft() - app.getAbsLeft()) / scaleX)
				+ marblePanel.getOffsetWidth();
	}

	/**
	 * @return suggestions model
	 */
	AutoCompletePopup getInputSuggestions() {
		return getLatexController().getAutocompletePopup();
	}

	protected void updatePreview() {
		if (getController().isInputAsText()) {
			return;
		}
		app.getKernel()
				.getInputPreviewHelper()
				.updatePreviewFromInputBar(
						getPreviewText(), geo, AlgebraInputW.getWarningHandler(this, app));
	}

	String getPreviewText() {
		if (getMathField() == null) {
			return getText();
		}
		String previewText = getMathField().getInternal().getPreviewText();
		return StringUtil.emptyTrim(previewText) ? getText() : previewText;
	}

	/**
	 * @return copy of this item
	 */
	public abstract RadioTreeItem copy();

	@Override
	public abstract void insertString(String text);

	@Override
	public void updateSyntaxTooltip(@NonNull SyntaxHint sh) {
		toastController.updateSyntaxTooltip(sh);
	}

	/**
	 * Cancel editing
	 */
	public void cancelEditing() {
		stopEditing(getText(), getPreviewText(), null);
		updateIcons(this.errorMessage != null);
		app.getActiveEuclidianView().requestFocus();
	}

	protected void renderLatex(String text0, Widget w, boolean isInput) {
		if (!isInput) {
			replaceToCanvas(text0, w);
		}
	}

	protected void updateGUIFocus(boolean blurred) {
		if (geo == null) {
			updateEditorFocus(blurred);
		}
	}

	@Override
	public boolean getAutoComplete() {
		return true;
	}

	@Override
	public boolean isSuggesting() {
		return getLatexController().isSuggesting();
	}

	/**
	 * Update pixel ratio of the editor.
	 *
	 * @param pixelRatio
	 *            pixel ratio
	 */
	public void setPixelRatio(double pixelRatio) {
		// only for LaTeX
	}

	protected void updateAfterRedefine(boolean success) {
		setEnabled(false);
		doUpdateAfterRedefine(success);
		if (av != null && geo != null) {
			// DOM focus has to stay in applet, logical focus goes to GeoTabber
			app.getSelectionManager().setSelectedGeos(List.of(geo));
			app.getAccessibilityManager().setTabOverGeos();
			av.getElement().focus();
		}
	}

	/**
	 *
	 * @return if the item is the input or not.
	 */
	public boolean isInputTreeItem() {
		return getAV().getInputTreeItem() == this;
	}

	/**
	 * @return math field
	 */
	public MathFieldW getMathField() {
		return null;
	}

	/**
	 * Start editing.
	 *
	 * @return whether editing is possible
	 */
	public boolean onEditStart() {
		if (!isInputTreeItem() && compositeFocus != null) {
			compositeFocus.blur();
		}
		String text;
		if (geo == null) {
			text = getText();
		} else if (AlgebraItem.needsPacking(geo)) {
			text = geo.getLaTeXDescriptionRHS(false, StringTemplate.editorTemplate);
		} else {
			text = geo.getDefinitionForEditor();
		}

		if (geo != null && lastInput != null) {
			text = lastInput;
		}
		if (text == null) {
			return false;
		}

		inputControl.hideInputMoreButton();
		prepareEdit(text);
		requestEditorFocus();
		// canvas.addBlurHandler(getLatexController());
		CancelEventTimer.keyboardSetVisible();
		ClickStartHandler.init(main, new ClickStartHandler(false, false) {
			@Override
			public void onClickStart(int x, int y, final PointerEventType type) {
				app.getSelectionManager().resetKeyboardSelection();
				getLatexController().setOnScreenKeyboardTextField();
			}
		});

		return true;
	}

	protected void requestEditorFocus() {
		// Needed only for LaTeXTreeItem
	}

	void prepareEdit(String text) {
		clearErrorLabel();
		removeDummy();
		renderLatex(text, true);
		if (outputPanel != null
				&& !isInputTreeItem()
				&& isAlgebraStyle(AlgebraStyle.DEFINITION_AND_VALUE)) {
			definitionValuePanel.clear();
			definitionValuePanel.add(outputPanel);
			content.add(definitionValuePanel);
		}
		app.getKernel().getInputPreviewHelper().clear();
		updatePreview();
	}

	/**
	 * Move caret to click position.
	 *
	 * @param x
	 *            caret x in canvas
	 * @param y
	 *            caret y in canvas
	 */
	public void adjustCaret(double x, double y) {
		// Needed only for LaTeXTreeItem
	}

	/**
	 * Update font size of editor
	 */
	public void updateFonts() {
		if (dummyLabel != null) {
			updateFont(dummyLabel);
		}
	}

	/**
	 * @return LaTeX content of editor
	 */
	protected String getEditorLatex() {
		return "";
	}

	protected void doUpdate() {
		setEnabled(false);
		setNeedsUpdate(false);
		if (typeChanged()) {
			updateTreeItemAfterTypeChanged();
			return;
		}
		if (hasMarblePanel()) {
			marblePanel.update();
		}

		if (controls != null) {
			controls.updateAnimPanel();
		}

		if (!isInputTreeItem() && mayNeedOutput()) {
			buildItemContent();
		} else {
			updateTextItems();
		}

		if (definitionValuePanel != null) {
			updateFont(definitionValuePanel);
		}
		updateDataTest();
	}

	void rebuildCompositeFocus() {
		if (!controller.isEditing() && compositeFocusAssembler != null) {
			compositeFocusAssembler.rebuild(createFocusAccess(), AVFocusContributorFactory.forItem(this));
		}
	}

	protected void rebuild() {
		unregisterCompositeFocus();
		resetCanvas();
		outputPanel = null;
		doUpdate();
		if (compositeFocusAssembler != null) {
			compositeFocusAssembler.rebuild(createFocusAccess(), AVFocusContributorFactory.forItem(this));
		}
		// if type has changed, a new item is already registered.
		if (!typeChanged()) {
			registerCompositeFocus();
		}
	}

	protected void resetCanvas() {
		canvas = null;
	}

	/**
	 * Removes the {@link #geo} from the {@link #av} and forces the creation of a new
	 * RadioTreeItem with the given {@link #geo}
	 */
	protected void updateTreeItemAfterTypeChanged() {
		av.remove(geo);
		av.add(geo, false);
	}

	protected void setEnabled(boolean b) {
		// Needed only for LaTeXTreeItem
	}

	/**
	 * Prevent blur handling in the next 200ms.
	 */
	public void preventBlur() {
		getController().preventBlur();
	}

	/**
	 * Switches editor to text mode
	 *
	 * @param plainTextMode
	 *            switches editor to text mode
	 */
	protected void onInputModeChange(boolean plainTextMode) {
		// Needed only for LaTeXTreeItem
	}

	/**
	 * Initialize LaTeX input
	 *
	 * @return this
	 */
	public RadioTreeItem initInput() {
		insertHelpToggle();

		content.addStyleName("scrollableTextBox");
		content.addStyleName("noPreview");
		renderLatex("", false);
		new FocusableWidget(AccessibilityGroup.ALGEBRA_ITEM, null, content) {
			@Override
			protected void focus(Widget widget) {
				setFocus(true);
			}
		}.attachTo(app);
		getHelpToggle().setIndex(1);
		inputControl.addInputControls();
		return this;
	}

	/**
	 * @return width of the whole item
	 */
	public int getItemWidth() {
		return geo == null ? main.getOffsetWidth() : getOffsetWidth();
	}

	@Override
	public void setUndefinedVariables(String vars) {
		WarningErrorHandler.setUndefinedVariables(vars);
	}

	/**
	 * Clear the list of undefined variables.
	 */
	public void clearUndefinedVariables() {
		WarningErrorHandler.setUndefinedVariables(null);
	}

	/**
	 * Called when editing stops.
	 */
	public void onStopEdit() {
		// for slider only
	}

	/**
	 * Open settings context menu for this item.
	 */
	public void openMoreMenu() {
		controls.openMoreMenu();
	}

	/**
	 * Focuses the first element of the settings context menu
	 */
	public void focusFirstMoreMenuElement() {
		if (!hasMoreMenu()) {
			return;
		}
		controls.focusFirstMoreMenuElement();
	}

	/**
	 * @return whether this item has the 3 dot menu.
	 */
	public boolean hasMoreMenu() {
		return inputControl.hasMoreMenu();
	}

	/**
	 * @return Height of the editor
	 */
	public int getEditHeight() {
		int outputHeight = outputPanel == null ? 0 : outputPanel.getOffsetHeight();
		return getOffsetHeight() - outputHeight;
	}

	/**
	 * set the focused style for input bar
	 * @param focused true if editing started
	 */
	public void setFocusedStyle(boolean focused, boolean isKeyboardFocus) {
		if (isInputTreeItem()) {
			if (focused) {
				getWidget()
						.getElement()
						.getParentElement()
						.addClassName(isKeyboardFocus ? "keyboardFocus" : "focused");
			} else {
				getWidget().getElement().getParentElement().removeClassName("keyboardFocus");
				getWidget().getElement().getParentElement().removeClassName("focused");
			}
		}
	}

	/**
	 * if empty input bar remove cursor, put help text,
	 * and disable focus
	 */
	public void resetInputBarOnBlur() {
		if (isEmpty() && isInputTreeItem()) {
			addDummyLabel();
		}
		setFocusedStyle(false, false);
	}

	protected void updateDataTest() {
		updateDataTest(index);
	}

	@Override
	public void updateDataTest(int index) {
		if (marblePanel != null) {
			marblePanel.setIndex(index);
		}
		DataTest.ALGEBRA_ITEM_SYMBOLIC_BUTTON.applyWithIndex(symbolicButton, index);
		DataTest.ALGEBRA_OUTPUT_ROW.applyWithIndex(outputPanel, index);

		if (isInputTreeItem()) {
			DataTest.ALGEBRA_INPUT.apply(content);
		}

		if (controls != null) {
			controls.updateDataTest(index);
		}
	}

	/**
	 * Set index, update UI (for SciCalc) and data-text attributes.
	 * @param index index used in UI (1-based)
	 */
	public void setIndex(int index) {
		this.index = index;
		updateDataTest();
	}

	public Canvas getCanvas() {
		return this.canvas;
	}

	public AlgebraOutputPanel getOutputPanel() {
		return this.outputPanel;
	}

	public boolean isLatex() {
		return this.latex;
	}

	/**
	 * Insert string (like autocomplete) but with math support
	 * @param string math content
	 */
	public void insertMath(String string) {
		// Needed only for LaTeXTreeItem
	}

	/**
	 * @return whether this item currently has active composite focus
	 */
	public boolean hasActiveCompositeFocus() {
		return compositeFocus != null && compositeFocus.hasFocus();
	}

	/**
	 * @return whether it is the last item or not
	 */
	public boolean isLastRadioTreeItem() {
		return index == getAV().getItemCount();
	}

	private boolean getAsBoolean() {
		return geo.doHighlighting();
	}

	public ItemControls getControls() {
		return controls;
	}

	/**
	 * Unregisters the composite focus container from the accessibility manager,
	 * if it is currently registered.
	 */
	public void registerCompositeFocus() {
		if (compositeFocus != null) {
			app.getAccessibilityManager().registerCompositeFocusContainer(compositeFocus);
		}
	}

	/**
	 * Unregisters the composite focus container from the accessibility manager,
	 * if it is currently registered.
	 */
	public void unregisterCompositeFocus() {
		if (compositeFocus != null) {
			app.getAccessibilityManager().unregisterCompositeFocusContainer(compositeFocus);
		}
	}
}
