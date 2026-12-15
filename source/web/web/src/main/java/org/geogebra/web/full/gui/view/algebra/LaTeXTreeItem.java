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

import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.main.ScreenReader;
import org.geogebra.common.util.CommandSyntaxLookupImpl;
import org.geogebra.common.util.StringUtil;
import org.geogebra.editor.share.controller.MatrixResizeController;
import org.geogebra.editor.share.editor.MathFieldInternal;
import org.geogebra.editor.share.serializer.TeXSerializer;
import org.geogebra.editor.web.MathFieldW;
import org.geogebra.web.editor.MathFieldProcessing;
import org.geogebra.web.full.gui.util.SyntaxAdapterImplWithPaste;
import org.geogebra.web.html5.gui.util.Dom;
import org.geogebra.web.html5.util.DataTest;
import org.gwtproject.canvas.client.Canvas;
import org.gwtproject.event.dom.client.BlurEvent;
import org.gwtproject.user.client.ui.FlowPanel;

import com.himamis.retex.renderer.web.FactoryProviderGWT;

import elemental2.dom.FocusEvent;
import jsinterop.base.Js;

public class LaTeXTreeItem extends RadioTreeItem {

	private MathFieldW mf;
	private MatrixResizePopup resizePopup;
	private PiecewiseButtons piecewiseButtons;

	public LaTeXTreeItem(Kernel kernel, AlgebraViewW av) {
		super(kernel, av);
	}

	protected LaTeXTreeItem(GeoElement geo) {
		super(geo);
	}

	protected static LaTeXTreeItem of(GeoElement geo) {
		LaTeXTreeItem ret = new LaTeXTreeItem(geo);
		ret.buildGui();
		return ret;
	}

	@Override
	public void insertMath(String string) {
		if (mf != null) {
			mf.getInternal().convertAndInsert(string);
		}
	}

	@Override
	public void setText(String text) {
		if (!"".equals(text)) {
			removeDummy();
		}
		if (mf != null) {
			if (isTextItem()) {
				mf.getInternal().setPlainText(text);
			} else {
				mf.parse(text);
			}
		}
		inputControl.ensureInputMoreMenu();
		updateEditorAriaLabel(text);
		updatePreview();
	}

	@Override
	public String getText() {
		if (mf == null) {
			return "";
		}
		return mf.getText();
	}

	@Override
	public String getCommand() {
		return controller.getCommand(mf);
	}

	private void initMathField() {
		if (latexItem == null) {
			latexItem = new FlowPanel();
		}

		FactoryProviderGWT.ensureLoaded();
		mf = new MathFieldW(
				new SyntaxAdapterImplWithPaste(app.getKernel()),
				latexItem,
				canvas,
				getLatexController(),
				app.getEditorFeatures());
		mf.getInternal().getInputController().setCommandSyntaxLookup(new CommandSyntaxLookupImpl(app));
		mf.getInternal().setLocalization(loc);
		DataTest.ALGEBRA_INPUT.apply(mf.getInputTextArea());
		mf.setExpressionReader(ScreenReader.getExpressionReader(app));
		updateEditorAriaLabel("");
		MatrixResizeController matrixResizeController = mf.getInternal().getMatrixResizeController();
		mf.getInternal().registerMathFieldInternalListener(this::styleContentIfMatrix);
		styleContentIfMatrix(mf.getInternal());
		resizePopup = new MatrixResizePopup(matrixResizeController, mf, app, this::onKeyTyped);
		matrixResizeController.addListener(resizePopup);
		piecewiseButtons = new PiecewiseButtons(mf, latexItem, loc, () -> onEditorBlur(null));
		mf.setFontSize(getFontSize());
		mf.getInternal().registerMathFieldInternalListener(syntaxController);
		mf.setPixelRatio(app.getPixelRatio());
		mf.setOnBlur((blurEvent) -> {
			// editing goes on while a button of a piecewise function has the focus
			if (blurEvent == null
					|| !piecewiseButtons.isButton(
							Js.<FocusEvent>uncheckedCast(blurEvent.getNativeEvent()).relatedTarget)) {
				onEditorBlur(blurEvent);
			}
			mf.getInternal().getMatrixResizeController().removeListener(resizePopup);
		});
		mf.setOnFocus(focusEvent -> {
			setFocusedStyle(true, false);
			mf.getInternal().getMatrixResizeController().addListener(resizePopup);
			resizePopup.stateChanged(mf.getInternal().getMatrixResizeController().getState());
			piecewiseButtons.attach();
			updateAriaLabel();
		});
	}

	private void onEditorBlur(BlurEvent blurEvent) {
		toastController.hide();
		resizePopup.hide();
		piecewiseButtons.detach();
		controller.onBlur(blurEvent);
	}

	private void styleContentIfMatrix(MathFieldInternal mathFieldInternal) {
		boolean containsMatrix =
				mathFieldInternal.getMatrixResizeController().getState().containsMatrix();
		Dom.toggleClass(content, "hasMatrix", containsMatrix);
	}

	private void updateEditorAriaLabel(String text) {
		if (mf != null) {
			if (!StringUtil.emptyTrim(text)) {
				String label = ScreenReader.getAriaExpression(app, mf.getFormula(), ariaPreview);
				if (StringUtil.empty(label)) {
					label = mf.getDescription();
				}
				mf.setAriaLabel(label);
			} else {
				mf.setAriaLabel(loc.getMenu("EnterExpression"));
			}
		}
	}

	@Override
	public void adjustCaret(double x, double y) {
		if (mf != null) {
			mf.adjustCaret(x, y, app.getGeoGebraElement().getScaleX());
		}
	}

	@Override
	public final void updateFonts() {
		if (mf != null) {
			mf.setFontSize(getFontSize());
		}

		if (dummyLabel != null) {
			updateFont(dummyLabel);
		}
	}

	@Override
	public void insertString(String text) {
		new MathFieldProcessing(mf)
				.autocomplete(app.getParserFunctions().toEditorAutocomplete(text, loc));
	}

	@Override
	protected String getEditorLatex() {
		return mf == null ? null : TeXSerializer.serialize(mf.getFormula().getRootNode());
	}

	@Override
	protected void requestEditorFocus() {
		getMathField().requestViewFocus();
	}

	@Override
	protected void updateAriaLabel() {
		if (mf != null) {
			updateEditorAriaLabel(getText());
		}
	}

	@Override
	protected void setEnabled(boolean enabled) {
		if (mf != null) {
			mf.setEnabled(false);
		}
		if (resizePopup != null) {
			resizePopup.hide();
		}
		if (piecewiseButtons != null) {
			piecewiseButtons.detach();
		}
	}

	@Override
	protected void setEditorFocus(boolean focus) {
		mf.setFocus(focus);
	}

	@Override
	protected void onInputModeChange(boolean plainTextMode) {
		mf.setPlainTextMode(plainTextMode);
	}

	@Override
	public MathFieldW getMathField() {
		return mf;
	}

	@Override
	protected boolean ensureCanvas() {
		if (canvas == null) {
			canvas = Canvas.createIfSupported();
			initMathField();
			return true;
		}
		if (mf == null) {
			initMathField();
		}

		return false;
	}

	@Override
	protected void resetCanvas() {
		canvas = null;
		mf = null;
	}

	@Override
	public RadioTreeItem copy() {
		return LaTeXTreeItem.of(geo);
	}

	@Override
	public void setPixelRatio(double pixelRatio) {
		if (mf != null) {
			mf.setPixelRatio(pixelRatio);
			mf.repaint();
		}
	}

	/**
	 * @return associated math input; initialize if needed
	 */
	public MathFieldW getMathFieldSafe() {
		ensureCanvas();
		return getMathField();
	}
}
