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

package org.geogebra.web.richtext.impl;

import org.geogebra.web.richtext.Editor;
import org.geogebra.web.richtext.EditorChangeListener;
import org.gwtproject.dom.style.shared.Unit;
import org.gwtproject.user.client.ui.HTML;
import org.gwtproject.user.client.ui.Widget;
import org.jspecify.annotations.NonNull;

import elemental2.core.Global;
import elemental2.dom.CanvasRenderingContext2D;

/**
 * Inline text editor based on Carota.
 */
public class CarotaEditor implements Editor {

	private static final String INVISIBLE = "invisible";

	private final Widget widget;
	private final CarotaDocument editor;
	private EditorChangeListener listener;
	private int width = -1;

	/**
	 * Create a new instance of Carota editor.
	 */
	public CarotaEditor(int padding) {
		widget = createWidget(padding);
		editor = Carota.get().getEditor().create(widget.getElement());
		editor.setExternalPaint(true);
	}

	private Widget createWidget(int padding) {
		HTML html = new HTML();
		html.setStyleName("mowWidget");
		String origin = "-" + padding + "px ";
		html.getElement().getStyle().setProperty("transformOrigin", origin + origin);
		html.getElement().getStyle().setProperty("boxSizing", "border-box");
		html.getElement().getStyle().setMargin(padding, Unit.PX);
		return html;
	}

	@Override
	public void focus(final int x, final int y) {
		int ordinal = editor.byCoordinate(x, y).getOrdinal();
		editor.select(ordinal, ordinal, true);
	}

	@Override
	public void draw(CanvasRenderingContext2D context2D) {
		editor.draw(context2D);
	}

	@Override
	public void setWidth(int width) {
		if (this.width == width) {
			return;
		}
		this.width = width;
		editor.setWidth(width);
		listener.onInput();
	}

	@Override
	public String getHyperlinkRangeText() {
		return editor.hyperlinkRange().plainText();
	}

	@Override
	public String getSelectionRangeText() {
		return editor.selectedRange().plainText();
	}

	@Override
	public void setSelection(String text) {
		editor.insert(text);
	}

	@Override
	public String urlByCoordinate(int x, int y) {
		return editor.urlByCoordinate(x, y);
	}

	@Override
	public void setHyperlinkUrl(String url) {
		editor.setHyperlinkUrl(url);
	}

	@Override
	public void reload() {
		if (Carota.get() != null) {
			Carota.get().getText().getCache().clear();
		}
		editor.load(editor.save());
	}

	@Override
	public Widget getWidget() {
		return widget;
	}

	@Override
	public void setContent(String content) {
		editor.load(Global.JSON.parse(content));
	}

	@Override
	public void setListener(final EditorChangeListener listener) {
		this.listener = listener;
		new EventThrottle(editor).setListener(listener);
	}

	@Override
	public void deselect() {
		int end = editor.documentRange().getEnd() - 1;
		editor.select(end, end, false);
	}

	@Override
	public void format(String key, Object val) {
		CarotaRange selection = editor.selectedRange();
		CarotaRange range =
				selection.getStart() == selection.getEnd() ? editor.documentRange() : selection;
		range.setFormatting(key, val);
	}

	@Override
	public void formatDocument(@NonNull String key, @NonNull Object value) {
		editor.documentRange().setFormatting(key, value);
	}

	@Override
	public void enableAutoFontSize(int @NonNull [] fontSizes, double availableHeight) {
		if (width > 0) {
			editor.enableAutoFontSize(fontSizes, availableHeight);
		}
	}

	@Override
	public void disableAutoFontSize() {
		editor.disableAutoFontSize();
	}

	@Override
	public boolean fitsAtFontSize(double fontSize, double availableHeight) {
		return width <= 0 || editor.fitsAtFontSize(fontSize, width, availableHeight);
	}

	@Override
	public <T> T getFormat(String key, T fallback) {
		return getRange().getFormattingValue(key, fallback);
	}

	@Override
	public void insertHyperlink(String url, String text) {
		editor.insertHyperlink(url, text);
	}

	@Override
	public String getContent() {
		return Global.JSON.stringify(editor.save());
	}

	@Override
	public void switchListTo(String listType) {
		editor.switchListTo(getRange(), listType);
	}

	@Override
	public String getListStyle() {
		return getRange().getListStyle();
	}

	@Override
	public int getMinHeight() {
		return editor.getFrame().getHeight();
	}

	@Override
	public void setExternalScale(double sx) {
		editor.setExternalScale(sx);
	}

	@Override
	public void addInsertFilter(Carota.InsertFilter handleInsert) {
		editor.insertFilters.push(handleInsert);
	}

	private CarotaRange getRange() {
		if (isEditing()) {
			return editor.selectedRange();
		} else {
			return editor.documentRange();
		}
	}

	@Override
	public String getHyperLinkURL() {
		return editor.selectedRange().getFormattingValue("url", "");
	}

	private boolean isEditing() {
		return !getWidget().getElement().hasClassName(INVISIBLE);
	}
}
