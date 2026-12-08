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

package org.geogebra.common.move.ggtapi.models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.geogebra.common.GeoGebraConstants;
import org.geogebra.common.move.ggtapi.models.Material.MaterialType;
import org.geogebra.common.move.ggtapi.models.json.JSONObject;
import org.geogebra.common.move.ggtapi.requests.MaterialCallbackI;
import org.geogebra.common.util.HttpRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GeoGebraTubeAPIUploadTest {

	private final MaterialRestAPI restApi = mock(MaterialRestAPI.class);
	private final MaterialCallbackI callback = mock(MaterialCallbackI.class);
	private String postedUrl;
	private String postedBody;
	private GeoGebraTubeAPI api;

	@BeforeEach
	void setupApi() {
		AuthenticationModel model = mock(AuthenticationModel.class);
		when(model.getLoggedInUser()).thenReturn(new GeoGebraTubeUser("token123"));
		ClientInfo client = new ClientInfo();
		client.setModel(model);
		client.setLanguage("en");
		client.setType("phone");
		client.setAppName(GeoGebraConstants.GRAPHING_APPCODE);
		api = new GeoGebraTubeAPI(false) {
			@Override
			protected HttpRequest createHttpRequest() {
				return new HttpRequest() {
					@Override
					public void sendRequestPost(
							String method, String url, String post, AjaxCallback ajaxCallback) {
						postedUrl = url;
						postedBody = post;
					}
				};
			}

			@Override
			protected MaterialRestAPI getMaterialRestAPI() {
				return restApi;
			}

			@Override
			public boolean parseUserDataFromResponse(GeoGebraTubeUser user, String response) {
				return false;
			}
		};
		api.setClient(client);
	}

	@Test
	void worksheetGoesToLegacyApi() throws Exception {
		api.uploadMaterial(
				new MaterialUpload("abcd1234", "S", "Circle", "UEsDB", MaterialType.ggb, false), callback);
		assertEquals(GeoGebraTubeAPI.url, postedUrl);
		JSONObject task = task();
		assertEquals("abcd1234", task.getString("id"));
		assertEquals("Circle", task.getString("title"));
		assertEquals("S", task.getString("visibility"));
		assertFalse(task.has("parent"));
	}

	@Test
	void notesGoToLegacyApi() throws Exception {
		api.uploadMaterial(
				new MaterialUpload(null, "P", "Board", "UEsDB", MaterialType.ggs, true), callback);
		assertNotNull(postedBody);
		assertEquals("applet", task().getString("type"));
	}

	@Test
	void templateGoesToRestApi() {
		MaterialUpload upload =
				new MaterialUpload(null, "P", "Template", "UEsDB", MaterialType.ggsTemplate, false);
		api.uploadMaterial(upload, callback);
		assertNull(postedBody, "templates must not be sent to the legacy API");
		verify(restApi).uploadMaterial(eq(upload), any());
	}

	private JSONObject task() throws Exception {
		return new JSONObject(postedBody).getJSONObject("request").getJSONObject("task");
	}
}
