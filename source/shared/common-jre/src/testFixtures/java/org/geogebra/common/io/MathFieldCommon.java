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

package org.geogebra.common.io;

import java.util.ArrayList;

import org.geogebra.common.util.SyntaxAdapterImpl;
import org.geogebra.editor.share.catalog.TemplateCatalog;
import org.geogebra.editor.share.controller.CursorController;
import org.geogebra.editor.share.editor.MathField;
import org.geogebra.editor.share.editor.MathFieldInternal;
import org.geogebra.editor.share.editor.SyntaxAdapter;
import org.geogebra.editor.share.event.ClickListener;
import org.geogebra.editor.share.event.FocusListener;
import org.geogebra.editor.share.event.KeyListener;
import org.geogebra.editor.share.tree.Formula;

import com.himamis.retex.renderer.share.TeXIcon;

public class MathFieldCommon implements MathField {

	private final TemplateCatalog catalog;
	private final MathFieldInternal internal;
	private TeXIcon icon;
	private boolean copyPasteButtonsVisible;

	/**
	 * @param adapter syntax adapter
	 */
	public MathFieldCommon(TemplateCatalog catalog, SyntaxAdapter adapter) {
		this.catalog = catalog;
		internal = new MathFieldInternal(this);
		internal.setSyntaxAdapter(adapter);
		internal.setFormula(new Formula(catalog));
	}

	@Override
	public void setTeXIcon(TeXIcon icon) {
		this.icon = icon;
	}

	/**
	 * @return the formula as last rendered
	 */
	public TeXIcon getTeXIcon() {
		return icon;
	}

	@Override
	public boolean showKeyboard() {
		// stub
		return false;
	}

	@Override
	public void showCopyPasteButtons() {
		copyPasteButtonsVisible = true;
	}

	/**
	 * @return whether the copy and paste buttons are shown
	 */
	public boolean isCopyPasteButtonsVisible() {
		return copyPasteButtonsVisible;
	}

	@Override
	public void requestViewFocus() {
		// stub
	}

	@Override
	public void setFocusListener(FocusListener focusListener) {
		// stub
	}

	@Override
	public void setClickListener(ClickListener clickListener) {
		// stub
	}

	@Override
	public void setKeyListener(KeyListener keyListener) {
		// stub
	}

	@Override
	public void repaint() {
		// stub
	}

	@Override
	public void requestLayout() {
		// stub
	}

	@Override
	public boolean hasParent() {
		return false;
	}

	@Override
	public boolean hasFocus() {
		// stub
		return true;
	}

	@Override
	public TemplateCatalog getCatalog() {
		return catalog;
	}

	@Override
	public void hideCopyPasteButtons() {
		copyPasteButtonsVisible = false;
	}

	@Override
	public void scroll(int dx, int dy) {
		// stub
	}

	@Override
	public void fireInputChangedEvent() {
		// stub
	}

	@Override
	public void paste() {
		// stub
	}

	@Override
	public void copy() {
		// stub
	}

	@Override
	public boolean useCustomPaste() {
		return false;
	}

	@Override
	public MathFieldInternal getInternal() {
		return internal;
	}

	/**
	 * @param text
	 *            text to be inserted
	 */
	public void insertString(String text) {
		internal.insertString(text);
		internal.update();
	}

	/**
	 * @param syntaxAdapter syntax adapter
	 */
	public void setFormatConverter(SyntaxAdapterImpl syntaxAdapter) {
		internal.setSyntaxAdapter(syntaxAdapter);
	}

	/**
	 * @return caret path as a list of indices, from bottom up.
	 */
	public ArrayList<Integer> getCaretPath() {
		return CursorController.getPath(internal.getEditorState());
	}
}
