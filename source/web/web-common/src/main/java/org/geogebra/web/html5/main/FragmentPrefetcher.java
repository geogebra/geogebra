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

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import org.geogebra.common.move.ggtapi.models.AjaxCallback;
import org.geogebra.common.util.AsyncOperation;
import org.geogebra.common.util.debug.Log;
import org.geogebra.web.html5.util.HttpRequestW;

import com.google.gwt.core.client.GWT;

import elemental2.core.Global;
import elemental2.core.JsArray;
import elemental2.dom.DomGlobal;
import elemental2.dom.ServiceWorker;
import elemental2.dom.ServiceWorkerContainer;
import jsinterop.base.JsPropertyMap;

/**
 * Creates HTTP requests to fetch a fragment before it's needed. Prefetched
 * content can be consumed by OfflineLoadingStrategy
 */
public final class FragmentPrefetcher implements AjaxCallback {
	private static final int LAST_FRAGMENT = 14;
	private static final Map<Integer, FragmentPrefetcher> idToPrefetcher = new HashMap<>();

	private AsyncOperation<String> fetchCallback;
	private String content;

	private final int splitPoint;

	private FragmentPrefetcher(int splitPoint) {
		this.splitPoint = splitPoint;
	}

	/**
	 * @param splitPoint
	 *            split point number
	 * @return whether prefetch is currently in progress
	 */
	public static FragmentPrefetcher forSplitPoint(int splitPoint) {
		return idToPrefetcher.get(splitPoint);
	}

	/**
	 * In standalone mode notify service worker to fetch all fragments,
	 * unless they are already cached.
	 */
	public static void fetchAllIfStandalone() {
		if (DomGlobal.window.matchMedia("(display-mode: standalone)").matches) {
			fetchAllIfNotCached();
		}
	}

	/**
	 * @param callback
	 *            callback
	 */
	public void runAfterPrefetch(AsyncOperation<String> callback) {
		fetchCallback = callback;
		resolveCallbacks();
	}

	private static void fetchAllIfNotCached() {
		JsPropertyMap<Object> message = JsPropertyMap.of();
		JsArray<String> files = JsArray.of();
		for (int i = 1; i <= LAST_FRAGMENT; i++) {
			files.push(getURL(i));
		}
		message.set("cache", files);
		ServiceWorkerContainer serviceWorker = DomGlobal.navigator.serviceWorker;
		serviceWorker.getReady().then(registration -> {
			ServiceWorker active = Objects.requireNonNull(registration).getActive();
			if (active != null) {
				active.postMessage(Global.JSON.stringify(message));
			}
			return null;
		});
	}

	private void resolveCallbacks() {
		if (content != null && fetchCallback != null) {
			idToPrefetcher.remove(splitPoint);
			fetchCallback.callback(content);
		}
	}

	/**
	 * @param splitPoint
	 *            fragment ID
	 */
	public static void prefetch(int splitPoint) {
		if (forSplitPoint(splitPoint) == null) {
			final FragmentPrefetcher fragmentPrefetcher = new FragmentPrefetcher(splitPoint);
			idToPrefetcher.put(splitPoint, fragmentPrefetcher);
			fragmentPrefetcher.fetch();
		}
	}

	private void fetch() {
		final String url = getURL(splitPoint);
		new HttpRequestW().sendRequestPost("GET", url, null, this);
	}

	private static String getURL(int splitPoint) {
		return GWT.getModuleBaseURL() + "deferredjs/"
				+ GWT.getPermutationStrongName() + "/" + splitPoint
				+ ".cache.js";
	}

	@Override
	public void onSuccess(String response) {
		content = response;
		resolveCallbacks();
	}

	@Override
	public void onError(String error) {
		Log.warn("Prefetch failed for fragment " + splitPoint);
	}
}
