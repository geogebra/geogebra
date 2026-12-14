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

package org.geogebra.web.html5.main;

import static org.geogebra.gwtutil.JsObject.getAt;

import org.geogebra.common.util.StringUtil;
import org.geogebra.web.html5.util.CopyPasteW;
import org.geogebra.web.html5.util.GlobalHandlerRegistry;
import org.geogebra.web.html5.util.StringConsumer;
import org.gwtproject.dom.client.Element;

import elemental2.dom.DataTransfer;
import elemental2.dom.DataTransferItem;
import elemental2.dom.DragEvent;
import elemental2.dom.File;
import jsinterop.base.Js;

/**
 * Handles files dropped into GeoGebra.
 */
public class FileDropHandlerW {
	/**
	 * Register file drop handlers for the canvas of this application
	 *
	 * @param ce
	 *            Element that listens to the drop events
	 * @param app
	 *            application
	 */
	protected static void registerDropHandler(Element ce, AppW app, GlobalHandlerRegistry list) {
		if (ce == null) {
			return;
		}

		elemental2.dom.HTMLElement frameElement = Js.uncheckedCast(ce);

		list.addEventListener(frameElement, "dragover", (e) -> {
			e.preventDefault();
			e.stopPropagation();
			frameElement.style.borderColor = "#ff0000";
		});

		list.addEventListener(frameElement, "dragleave", (e) -> {
			e.preventDefault();
			e.stopPropagation();
			frameElement.style.borderColor = "#000000";
		});

		list.addEventListener(frameElement, "drop", (event) -> {
			DragEvent e = (DragEvent) event;
			e.preventDefault();
			e.stopPropagation();
			frameElement.style.borderColor = "#000000";
			DataTransfer dt = e.dataTransfer;
			if (dt == null) {
				return;
			}
			File fileToHandle = dt.files.getAt(0);
			if (fileToHandle != null) {
				// at first this tries to open the fileToHandle as image,
				// if not possible, try to open as ggb or ggt.
				if (!app.openFileAsImage(fileToHandle)) {
					app.openFile(fileToHandle);
				}
			} else if (dt.items.length > 0) {
				for (int i = 0; i < dt.items.length; i++) {
					insertText(getAt(dt.items, i), app);
				}
			}
		});
	}

	private static void insertText(DataTransferItem dt, AppW app) {
		final StringConsumer handler;
		if (dt.type.startsWith("image/")) {
			String ext = dt.type.split("[/+]")[1];
			handler = s -> app.imageDropHappened("drop." + ext, s);
		} else if (dt.type.equals("text/plain")) {
			handler = s -> CopyPasteW.pastePlainText(app, s);
		} else if (dt.type.equals("application/x-latex")
				|| dt.type.equals("application/mathml-presentation+xml")) {
			handler = s -> CopyPasteW.pasteFormula(app, s);
		} else {
			handler = null;
		}
		if (handler == null) {
			return;
		}
		dt.getAsString(text -> {
			if (!StringUtil.empty(text) && !"undefined".equals(text)) {
				handler.consume(text);
			}
			return null;
		});
	}
}
