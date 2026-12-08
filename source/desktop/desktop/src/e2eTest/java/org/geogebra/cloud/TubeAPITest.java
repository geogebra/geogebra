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

package org.geogebra.cloud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.geogebra.common.jre.util.Base64;
import org.geogebra.common.main.PreviewFeature;
import org.geogebra.common.move.ggtapi.events.LoginEvent;
import org.geogebra.common.move.ggtapi.models.AuthenticationModel;
import org.geogebra.common.move.ggtapi.models.ClientInfo;
import org.geogebra.common.move.ggtapi.models.GeoGebraTubeUser;
import org.geogebra.common.move.ggtapi.models.Material;
import org.geogebra.common.move.ggtapi.models.Material.MaterialType;
import org.geogebra.common.move.ggtapi.models.MaterialUpload;
import org.geogebra.common.move.ggtapi.models.Pagination;
import org.geogebra.common.move.ggtapi.operations.LogInOperation;
import org.geogebra.common.move.ggtapi.requests.MaterialCallbackI;
import org.geogebra.common.util.debug.Log;
import org.geogebra.desktop.headless.AppDNoGui;
import org.geogebra.desktop.main.LocalizationD;
import org.geogebra.desktop.move.ggtapi.models.AuthenticationModelD;
import org.geogebra.desktop.move.ggtapi.models.GeoGebraTubeAPID;
import org.geogebra.desktop.util.LoggerD;
import org.geogebra.desktop.util.UtilD;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class TubeAPITest {
	public static final String circleBase64 = Base64.encodeToString(
			UtilD.loadFileIntoByteArray("src/e2eTest/resources/circles.ggb"), false);
	private AppDNoGui app;

	@BeforeEach
	void setup() {
		app = new AppDNoGui(new LocalizationD(3), false);
	}

	@BeforeAll()
	static void startLogging() {
		Log.setLogger(new LoggerD());
	}

	private void updateUrls(GeoGebraTubeAPID api) {
		if ("e2e".equals(System.getProperty("ggb.env"))) {
			api.setURL("https://e2e.geogebra.org/api/json.php");
			api.setLoginURL("https://accounts-e2e.geogebra.org/api/index.php");
		}
	}

	/**
	 * Upload a simple file as new file
	 */
	@Test
	void testUpload() {

		GeoGebraTubeAPID api = getAuthAPI();
		final ArrayList<String> titles = new ArrayList<>();

		uploadMaterial(api, titles, null, null);

		awaitValidTitlesExact("upload", titles, 1);
	}

	@Test
	void testReupload() {
		final GeoGebraTubeAPID api = getAuthAPI();
		final ArrayList<String> titles = new ArrayList<>();

		uploadMaterial(api, titles, null, id -> uploadMaterial(api, titles, id, null));

		awaitValidTitlesExact("upload", titles, 2);
	}

	private void uploadMaterial(
			GeoGebraTubeAPID api, final ArrayList<String> titles, String id, final IdCallback callback) {

		MaterialUpload upload = new MaterialUpload(
				id + "",
				"O",
				"testfile" + new Date() + Math.random(),
				circleBase64,
				MaterialType.ggb,
				false);
		api.uploadMaterial(upload, new MaterialCallbackI() {

			@Override
			public void onLoaded(List<Material> result, Pagination meta) {
				if (result.size() > 0) {
					for (Material m : result) {
						titles.add(m.getTitle());
						if (callback != null) {
							callback.handle(m.getSharingKey());
						}
					}
				} else {
					titles.add("FAIL nothing uploaded");
				}
			}

			@Override
			public void onError(Throwable exception) {
				exception.printStackTrace();
				titles.add("FAIL " + exception.getMessage());
			}
		});
	}

	private static void awaitValidTitlesExact(String description, ArrayList<String> titles, int len) {
		awaitValidTitles(description, titles, len);
		assertEquals(len, titles.size(), "Wrong number of " + description + " results");
	}

	private static void awaitValidTitles(String description, ArrayList<String> titles, int len) {
		for (int i = 0; i < 20 && titles.size() < len; i++) {
			try {
				Thread.sleep(1000);
			} catch (InterruptedException e) {
				e.printStackTrace();
			}
		}
		for (String title : titles) {
			assertFalse(title.contains("FAIL"), "Wrong " + description + " result: " + title);
		}
	}

	private GeoGebraTubeAPID getAuthAPI() {
		return getAuthAPI(getToken());
	}

	private static String getToken() {
		Assumptions.assumeFalse(System.getProperty("materials.token") == null);
		return System.getProperty("materials.token").trim();
	}

	private GeoGebraTubeAPID getAuthAPI(String token) {
		boolean isBeta = PreviewFeature.isAvailable(PreviewFeature.RESOURCES_API_BETA);
		GeoGebraTubeAPID geoGebraTubeAPID = new GeoGebraTubeAPID(isBeta, getAuthClient(null, token));
		updateUrls(geoGebraTubeAPID);
		return geoGebraTubeAPID;
	}

	protected static ClientInfo getClient() {
		ClientInfo client = new ClientInfo();
		// client.setModel((AuthenticationModel) this.model);
		client.setType("desktop");
		client.setId("APITEST");
		client.setWidth(1024);
		client.setWidth(768);
		client.setLanguage("en");
		return client;
	}

	private static ClientInfo getAuthClient(LogInOperation op, String token) {
		ClientInfo client = getClient();
		AuthenticationModel auth = op != null ? op.getModel() : new AuthenticationModelD();
		GeoGebraTubeUser user = new GeoGebraTubeUser(token);

		user.setUserId(4951854);
		auth.onLogin(new LoginEvent(user, true, true, "{}"));
		client.setModel(auth);
		return client;
	}
}
