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

package org.geogebra.web.html5.util;

import static elemental2.dom.DomGlobal.navigator;
import static org.geogebra.gwtutil.JsObject.getAt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.geogebra.common.awt.GPoint2D;
import org.geogebra.common.euclidian.DrawableND;
import org.geogebra.common.euclidian.EmbedManager;
import org.geogebra.common.euclidian.EuclidianView;
import org.geogebra.common.euclidian.draw.DrawInline;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoFormula;
import org.geogebra.common.kernel.geos.GeoInline;
import org.geogebra.common.kernel.geos.GeoInlineText;
import org.geogebra.common.main.App;
import org.geogebra.common.move.ggtapi.models.json.JSONArray;
import org.geogebra.common.move.ggtapi.models.json.JSONException;
import org.geogebra.common.move.ggtapi.models.json.JSONObject;
import org.geogebra.common.util.AsyncOperation;
import org.geogebra.common.util.CopyPaste;
import org.geogebra.common.util.InternalClipboard;
import org.geogebra.common.util.StringUtil;
import org.geogebra.common.util.SyntaxAdapterImpl;
import org.geogebra.common.util.debug.Log;
import org.geogebra.gwtutil.JsObject;
import org.geogebra.gwtutil.NavigatorUtil;
import org.geogebra.web.html5.gui.util.BrowserStorage;
import org.geogebra.web.html5.main.AppW;
import org.gwtproject.core.client.Scheduler;
import org.gwtproject.dom.client.Element;

import elemental2.core.Function;
import elemental2.core.Global;
import elemental2.core.JsArray;
import elemental2.dom.Blob;
import elemental2.dom.BlobPropertyBag;
import elemental2.dom.ClipboardEvent;
import elemental2.dom.ClipboardItem;
import elemental2.dom.DataTransfer;
import elemental2.dom.DomGlobal;
import elemental2.dom.Event;
import elemental2.dom.EventListener;
import elemental2.dom.EventTarget;
import elemental2.dom.FileReader;
import elemental2.dom.HTMLImageElement;
import elemental2.dom.PermissionDescriptor;
import elemental2.dom.Response;
import elemental2.dom.URL;
import jsinterop.base.Js;
import jsinterop.base.JsPropertyMap;

public class CopyPasteW extends CopyPaste {

	private static final String pastePrefix = "ggbpastedata";

	private static final int defaultTextWidth = 300;
	private static final String CUSTOM_MIME = "web text/ggb";
	private static final String PLAIN_TEXT_MIME = "text/plain";
	private static boolean collectCopyCalls = false;
	private static final List<String[]> copyQueue = new ArrayList<>();

	/**
	 * @param data copied data
	 * @return blob URL to the data (as plain text)
	 */
	public static String asBlobURL(String data) {
		return URL.createObjectURL(
				new Blob(new JsArray<>(Blob.ConstructorBlobPartsArrayUnionType.of(data))));
	}

	/**
	 * @param app app
	 * @param formula LaTeX or MathML
	 */
	public static void pasteFormula(AppW app, String formula) {
		if (app.isWhiteboardActive()) {
			final EuclidianView ev = app.getActiveEuclidianView();

			final GeoFormula txt = new GeoFormula(
					app.getKernel().getConstruction(),
					new GPoint2D(ev.toRealWorldCoordX(-defaultTextWidth), 0));
			txt.setLabel(null);
			app.getDrawEquation().checkFirstCall();
			String asciiFormula = new SyntaxAdapterImpl(app.getKernel()).convertMath(formula);
			txt.setContent(asciiFormula);
			center(txt, ev, app);
		}
	}

	private static void center(GeoInline txt, EuclidianView ev, App app) {
		final DrawableND drawText = app.getActiveEuclidianView().getDrawableFor(txt);
		if (drawText != null) {
			drawText.update();
			((DrawInline) drawText).updateContent();
			Scheduler.get().scheduleDeferred(() -> {
				int x = (int) ((ev.getWidth() - txt.getWidth()) / 2);
				int y = (int) ((ev.getHeight() - txt.getHeight()) / 2);
				txt.setLocation(new GPoint2D(ev.toRealWorldCoordX(x), ev.toRealWorldCoordY(y)));
				drawText.update();

				ev.getEuclidianController().selectAndShowSelectionUI(txt);
				app.storeUndoInfo();
			});
		}
	}

	/**
	 * Start collecting copy actions triggered by a click
	 */
	public static void startCollectingCopyCalls() {
		collectCopyCalls = true;
	}

	/**
	 * Execute all collected copy actions that happened since last pointer down
	 */
	public static void stopCollectingCopyCalls() {
		if (collectCopyCalls) {
			collectCopyCalls = false;
			copyQueue.forEach(item -> writeToExternalClipboard(item[0], item[1]));
			copyQueue.clear();
		}
	}

	@Override
	public void copyToXML(App app, List<GeoElement> geos) {
		String textToSave = InternalClipboard.getTextToSave(app, geos, Global::escape);
		String formulas = geos.stream()
				.map(geo -> geo.toString(StringTemplate.editTemplate))
				.collect(Collectors.joining("\n"));
		saveToClipboard(textToSave, formulas);
	}

	/**
	 * @param toWrite text to be copied
	 * @return whether text is non-empty
	 */
	public static boolean writeToExternalClipboardIfNonempty(String toWrite) {
		if (StringUtil.empty(toWrite)) {
			return false;
		}
		writeToExternalClipboard(toWrite, null);
		BrowserStorage.LOCAL.setItem(pastePrefix, toWrite);
		return true;
	}

	/**
	 * @param toWrite string to be copied
	 */
	public static void writeToExternalClipboard(String toWrite, String external) {
		if (collectCopyCalls) {
			copyQueue.add(new String[] {toWrite, external});
			return;
		}
		if (copyToExternalSupported()) {
			// Supported in Chrome, Safari

			Function supportCheck =
					(Function) JsObject.of(DomGlobal.window).nestedGet("ClipboardItem.supports");
			JsPropertyMap<ClipboardItem.ConstructorItemsJsPropertyMapTypeParameterUnionType> mimeMap =
					JsPropertyMap.of();
			if (external == null
					|| supportCheck == null
					|| Js.isFalsy(supportCheck.call(null, CUSTOM_MIME))) {
				addMime(mimeMap, toWrite, PLAIN_TEXT_MIME);
			} else {
				addMime(mimeMap, toWrite, CUSTOM_MIME);
				addMime(mimeMap, external, PLAIN_TEXT_MIME);
			}
			navigator
					.clipboard
					.write(JsArray.of(new ClipboardItem(mimeMap)))
					.then(
							ignore -> {
								Log.debug("successfully wrote data to clipboard: "
										+ elemental2.core.JsObject.keys(mimeMap));
								return null;
							},
							(error) -> {
								Log.warn(error);
								Log.debug("writing data to clipboard failed");
								return null;
							});
		} else if (clipboardSupports("writeText")) {
			// Supported in Firefox

			navigator
					.clipboard
					.writeText(toWrite)
					.then(
							(ignore) -> {
								Log.debug("successfully wrote text to clipboard");
								return null;
							},
							(ignore) -> {
								Log.debug("writing text to clipboard failed");
								return null;
							});
		} else {
			Log.debug("Copy not supported");
		}
	}

	private static void addMime(
			JsPropertyMap<ClipboardItem.ConstructorItemsJsPropertyMapTypeParameterUnionType> map,
			String toWrite,
			String contentType) {
		BlobPropertyBag bag = BlobPropertyBag.create();
		bag.setType(contentType);
		Blob blob = new Blob(new JsArray<>(Blob.ConstructorBlobPartsArrayUnionType.of(toWrite)), bag);
		map.set(
				contentType, ClipboardItem.ConstructorItemsJsPropertyMapTypeParameterUnionType.of(blob));
	}

	private static void saveToClipboard(String toSave, String externalFallback) {
		String escapedContent = Global.escape(toSave);
		writeToExternalClipboardWithFallback(
				pastePrefix + DomGlobal.btoa(escapedContent), externalFallback);
	}

	/**
	 * Copies to external clipboard, adding a fallback based on local storage
	 * @param content clipboard content, preferably in a format understood by GGB
	 * @param external alternative representation of content, suitable for external apps
	 *
	 */
	public static void writeToExternalClipboardWithFallback(String content, String external) {
		if (!NavigatorUtil.isiOS() || copyToExternalSupported()) {
			writeToExternalClipboard(content, external);
		}
		BrowserStorage.LOCAL.setItem(pastePrefix, asBlobURL(content));
	}

	private static boolean copyToExternalSupported() {
		return clipboardSupports("write");
	}

	@Override
	public void pasteFromXML(final App app) {
		paste(app, text -> pasteText(app, text));
	}

	private static void handleStorageFallback(Consumer<String> callback) {
		DomGlobal.fetch(BrowserStorage.LOCAL.getItem(pastePrefix))
				.then(Response::text)
				.then(text -> {
					callback.accept(text);
					return null;
				});
	}

	@Override
	public void paste(App app, AsyncOperation<String> plainTextFallback) {
		pasteNative((AppW) app, text -> {
			if (text.startsWith(pastePrefix)) {
				pasteEncoded(app, text);
			} else {
				plainTextFallback.callback(text);
			}
		});
	}

	/**
	 * @param app application
	 * @param callback consumer for the pasted string
	 */
	public static void pasteNative(AppW app, Consumer<String> callback) {
		pasteNative(callback, image -> pasteImage(app, image));
	}

	/**
	 * @param callback consumer for the pasted string
	 * @param imageCallback consumer for base64-encoded image
	 */
	public static void pasteNative(Consumer<String> callback, Consumer<String> imageCallback) {
		if (clipboardSupports("read")) {
			// supported in Chrome
			navigator
					.clipboard
					.read()
					.then(
							(data) -> {
								for (int i = 0; i < data.length; i++) {
									ClipboardItem clipboardItem = getAt(data, i);
									for (int j = 0; j < clipboardItem.types.length; j++) {
										String type = getAt(clipboardItem.types, j);
										if (type.equals("image/png")) {
											FileReader reader = new FileReader();

											reader.addEventListener(
													"load",
													(ignore) -> imageCallback.accept(
															Objects.requireNonNull(reader.result).asString()),
													false);

											clipboardItem.getType("image/png").then((item) -> {
												reader.readAsDataURL(item);
												return null;
											});
										} else if (type.equals(CUSTOM_MIME)
												|| type.equals(PLAIN_TEXT_MIME)
												|| type.equals("text/uri-list")) {
											clipboardItem.getType(type).then((item) -> {
												readBlob(item, callback);
												return null;
											});
											return null;
										}
									}
								}
								return null;
							},
							(reason) -> {
								Log.debug("reading data from clipboard failed " + reason);
								handleStorageFallback(callback);
								return null;
							});
		} else if (clipboardSupports("readText")) {
			// not sure if any browser enters this at the time of writing
			navigator
					.clipboard
					.readText()
					.then(
							(text) -> {
								callback.accept(text);
								return null;
							},
							(reason) -> {
								Log.debug("reading text from clipboard failed: " + reason);
								handleStorageFallback(callback);
								return null;
							});
		} else {
			handleStorageFallback(callback);
		}
	}

	/**
	 * @param app application
	 * @param text clipboard content
	 * @return whether this is valid encoding of GGB paste data
	 */
	public static boolean pasteIfEncoded(App app, String text) {
		if (text.startsWith(pastePrefix)) {
			pasteEncoded(app, text);
			return true;
		}
		return false;
	}

	private static void pasteText(App app, String text) {
		if (text.startsWith(pastePrefix)) {
			pasteEncoded(app, text);
		} else {
			pastePlainText(app, text);
		}
	}

	private static void pasteEncoded(App app, String text) {
		String escapedContent = DomGlobal.atob(text.substring(pastePrefix.length()));
		pasteGeoGebraXML(app, Global.unescape(escapedContent));
	}

	private static void pasteImage(AppW app, String encodedImage) {
		if (app.getGuiManager() != null && app.getGuiManager().toolbarHasImageMode()) {
			app.urlDropHappened(encodedImage, null, null, null);
		}
	}

	/**
	 * Currently only works
	 * @param app application
	 * @param plainText plain text
	 */
	public static void pastePlainText(final App app, String plainText) {
		if (app.isWhiteboardActive()) {
			final EuclidianView ev = app.getActiveEuclidianView();

			final GeoInlineText txt = new GeoInlineText(
					app.getKernel().getConstruction(),
					new GPoint2D(ev.toRealWorldCoordX(-defaultTextWidth), 0));
			txt.setSize(defaultTextWidth, GeoInlineText.DEFAULT_HEIGHT);
			txt.setLabel(null);

			JSONArray array = new JSONArray();
			JSONObject object = new JSONObject();
			try {
				object.put("text", plainText);
			} catch (JSONException e) {
				Log.error(e.getMessage());
				return;
			}
			array.put(object);
			txt.setContent(array.toString());
			center(txt, ev, app);
		}
	}

	private static ArrayList<String> separateXMLLabels(String clipboardContent, int endline) {
		return new ArrayList<>(Arrays.asList(clipboardContent.substring(0, endline).split(" ")));
	}

	private static void pasteGeoGebraXML(App app, String clipboardContent) {
		int endline = clipboardContent.indexOf('\n');

		ArrayList<String> copiedXMLLabels = separateXMLLabels(clipboardContent, endline);

		endline++;
		while (clipboardContent.startsWith(InternalClipboard.imagePrefix, endline)
				|| clipboardContent.startsWith(InternalClipboard.embedPrefix, endline)) {
			int nextEndline = clipboardContent.indexOf('\n', endline);
			String line = clipboardContent.substring(endline, nextEndline);

			String[] tokens = line.split(" ", 3);
			if (tokens.length == 3) {
				handleSpecialLine(tokens, app);
			}
			endline = nextEndline + 1;
		}

		String copiedXML = clipboardContent.substring(endline);

		Scheduler.get()
				.scheduleDeferred(
						() -> InternalClipboard.pasteGeoGebraXMLInternal(app, copiedXMLLabels, copiedXML));
	}

	private static void handleSpecialLine(String[] tokens, App app) {
		String prefix = tokens[0];
		String name = Global.unescape(tokens[1]);
		String content = tokens[2];
		if (InternalClipboard.imagePrefix.equals(prefix)) {
			ImageManagerW imageManager = ((AppW) app).getImageManager();
			// only add images if they come from a different app
			if (imageManager.getExternalImage(name, false) == null) {
				imageManager.addExternalImage(name, content);
				HTMLImageElement img = imageManager.getExternalImage(name, true);
				img.src = content;
			}
		} else {
			EmbedManager embedManager = app.getEmbedManager();
			if (embedManager != null) {
				embedManager.setContent(Integer.parseInt(name), content);
			}
		}
	}

	@Override
	public void duplicate(App app, List<GeoElement> geos) {
		InternalClipboard.duplicate(app, geos);
	}

	@Override
	public void clearClipboard() {
		BrowserStorage.LOCAL.setItem(pastePrefix, "");
	}

	@Override
	public void copyTextToSystemClipboard(String text) {
		Log.debug("copying to clipboard " + text);
		writeToExternalClipboard(text, null);
	}

	/**
	 * @param app application
	 * @param element event target
	 */
	public static void installCutCopyPaste(AppW app, Element element) {
		EventTarget target = Js.uncheckedCast(element);
		app.getGlobalHandlers().addEventListener(target, "paste", (event) -> {
			if (incorrectTarget(event.target)) {
				return;
			}
			DataTransfer clipboardData = Js.<ClipboardEvent>uncheckedCast(event).clipboardData;
			if (clipboardData.files.length > 0) {
				FileReader reader = new FileReader();
				reader.addEventListener("load", (ignore) -> pasteImage(app, reader.result.asString()));

				reader.readAsDataURL(clipboardData.files.getAt(0));
				return;
			}
			// try to paste the custom mime type first
			if (clipboardSupports("read")) {
				// supported in Chrome
				navigator
						.clipboard
						.read()
						.then(
								(data) -> {
									if (data == null) {
										return null;
									}
									for (int i = 0; i < data.length; i++) {
										ClipboardItem clipboardItem = getAt(data, i);
										for (int j = 0; j < clipboardItem.types.length; j++) {
											String type = getAt(clipboardItem.types, j);
											if (type.equals(CUSTOM_MIME)) {
												clipboardItem.getType(type).then((item) -> {
													readBlob(item, text -> pasteText(app, text));
													return null;
												});
												return null;
											}
										}
									}
									checkPlainTextPaste(app, clipboardData, event);
									return null;
								},
								(reason) -> {
									Log.debug("reading data from clipboard failed " + reason);
									checkPlainTextPaste(app, clipboardData, event);
									return null;
								});
			} else {
				checkPlainTextPaste(app, clipboardData, event);
			}
		});

		EventListener cutCopy = (event) -> {
			if (incorrectTarget(event.target)) {
				return;
			}

			CopyPaste.handleCutCopy(app, "cut".equals(event.type));
		};

		app.getGlobalHandlers().addEventListener(target, "copy", cutCopy);
		app.getGlobalHandlers().addEventListener(target, "cut", cutCopy);
	}

	private static void checkPlainTextPaste(AppW app, DataTransfer clipboardData, Event event) {
		String text = clipboardData.getData("text/plain");
		if (Js.isTruthy(text)) {
			pasteText(app, text);
			event.preventDefault(); // avoid conflict with Murok
			return;
		}

		pasteInternal(app);
	}

	/**
	 * Paste from internal keyboard
	 * @param app application
	 */
	public static void pasteInternal(AppW app) {
		handleStorageFallback(content -> {
			if (!StringUtil.empty(content)) {
				pasteGeoGebraXML(app, content);
			}
		});
	}

	/**
	 * @param tgt the target element of the event
	 * @return true if the event targets an input element or the consent dialog,
	 * in which case it should be handled by the browser
	 */
	public static boolean incorrectTarget(EventTarget tgt) {
		elemental2.dom.Element target = Js.uncheckedCast(tgt);
		return "INPUT".equalsIgnoreCase(target.tagName)
				|| "TEXTAREA".equalsIgnoreCase(target.tagName)
				|| "BR".equalsIgnoreCase(target.tagName)
				|| target.closest("[contenteditable=true],.qc-cmp2-container") != null;
	}

	private static void readBlob(Blob blob, Consumer<String> callback) {
		// in Chrome one could use blob.text().then(callback)
		// but the FileReader code is also compatible with Safari 13.1
		FileReader reader = new FileReader();
		reader.addEventListener("loadend", evt -> {
			if (reader.result != null) {
				callback.accept(reader.result.asString());
			}
		});
		reader.readAsText(blob);
	}

	private static void onPermission(AsyncOperation<Boolean> callback) {
		navigator
				.clipboard
				.read()
				.then(
						(data) -> {
							if (data == null || data.length == 0 || getAt(data, 0).types.length == 0) {
								callback.callback(false);
								return null;
							}

							String type = getAt(data, 0).types.getAt(0);
							if ("image/png".equals(type)) {
								callback.callback(true);
							} else if (PLAIN_TEXT_MIME.equals(type) || CUSTOM_MIME.equals(type)) {
								getAt(data, 0).getType(type).then((item) -> {
									callback.callback(Objects.requireNonNull(item).size > 0);
									return null;
								});
							}
							return null;
						},
						(ignore) -> {
							callback.callback(true);
							return null;
						});
	}

	/**
	 * Check if there is any readable content in the system clipboard (if supported),
	 * or the internal clipboard (if not)
	 */
	public static void checkClipboard(AsyncOperation<Boolean> callback) {
		if (clipboardSupports("read")) {
			if (Js.isTruthy(navigator.permissions)) {
				PermissionDescriptor descriptor = PermissionDescriptor.create();
				descriptor.setName("clipboard-read");
				navigator
						.permissions
						.query(descriptor)
						.then((result) -> {
							if (result != null && "granted".equals(result.state)) {
								onPermission(callback);
							} else {
								callback.callback(true);
							}
							return null;
						})
						.catch_(err -> {
							Log.debug("No read permission");
							callback.callback(true);
							return null;
						});
			} else {
				// Safari doesn't have navigator.permissions, checking content
				// directly triggers an extra popup on Mac -> just assume we can paste
				callback.callback(true);
			}
		} else {
			callback.callback(hasLocalPaste());
		}
	}

	private static Boolean hasLocalPaste() {
		return !StringUtil.empty(BrowserStorage.LOCAL.getItem(pastePrefix));
	}

	static boolean clipboardSupports(String s) {
		return Js.isTruthy(navigator.clipboard)
				&& Js.isTruthy(JsObject.of(navigator.clipboard).get(s));
	}
}
