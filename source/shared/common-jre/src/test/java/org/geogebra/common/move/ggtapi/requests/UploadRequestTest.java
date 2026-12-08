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

package org.geogebra.common.move.ggtapi.requests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.geogebra.common.GeoGebraConstants;
import org.geogebra.common.move.ggtapi.models.AuthenticationModel;
import org.geogebra.common.move.ggtapi.models.ClientInfo;
import org.geogebra.common.move.ggtapi.models.GeoGebraTubeUser;
import org.geogebra.common.move.ggtapi.models.Material;
import org.geogebra.common.move.ggtapi.models.Material.MaterialType;
import org.geogebra.common.move.ggtapi.models.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class UploadRequestTest {

	private ClientInfo client;

	@BeforeEach
	void setupClient() {
		AuthenticationModel model = Mockito.mock(AuthenticationModel.class);
		Mockito.when(model.getLoggedInUser()).thenReturn(new GeoGebraTubeUser("token123"));
		client = new ClientInfo();
		client.setModel(model);
		client.setLanguage("en");
		client.setWidth(800);
		client.setHeight(600);
		client.setType("web");
		client.setAppName(GeoGebraConstants.GRAPHING_APPCODE);
	}

	@Test
	void newMaterialWithoutParent() throws Exception {
		JSONObject task = taskOf(
				UploadRequest.getRequestElement(null, "S", "Circle", "UEsDB", MaterialType.ggb, null));
		assertEquals("upload", task.getString("-type"));
		assertFalse(task.has("id"), "a new material has no id");
		assertFalse(task.has("parent"));
		assertEquals("applet", task.getString("type"));
		assertEquals("Circle", task.getString("title"));
		assertEquals("en", task.getString("language"));
		assertEquals("S", task.getString("visibility"));
		assertEquals("UEsDB", task.getJSONObject("file").getString("-base64"));
		assertEquals(
				"web", task.getJSONObject("tags").getJSONArray("tag").getJSONObject(0).getString("-name"));
	}

	@Test
	void settingsWithoutParentDependOnApp() throws Exception {
		JSONObject settings = taskOf(
						UploadRequest.getRequestElement(null, "S", "Circle", "UEsDB", MaterialType.ggb, null))
				.getJSONObject("settings");
		assertEquals(GeoGebraConstants.GRAPHING_APPCODE, settings.getString("-appname"));
		assertEquals(800, settings.getInt("-width"));
		assertEquals(600, settings.getInt("-height"));
		assertTrue(settings.getBoolean("-undoredo"));
		assertFalse(settings.getBoolean("-reseticon"));
		assertFalse(settings.getBoolean("-menubar"));
		assertTrue(settings.getBoolean("-toolbar"));
		assertTrue(settings.getBoolean("-inputbar"));
		assertTrue(settings.getBoolean("-stylebar"));
		assertTrue(settings.getBoolean("-rightclick"));
		assertTrue(settings.getBoolean("-zoombuttons"));
	}

	@Test
	void notesHasNoInputBar() throws Exception {
		client.setAppName(GeoGebraConstants.NOTES_APPCODE);
		JSONObject settings = taskOf(
						UploadRequest.getRequestElement(null, "S", "Board", "UEsDB", MaterialType.ggs, null))
				.getJSONObject("settings");
		assertTrue(settings.getBoolean("-toolbar"));
		assertFalse(settings.getBoolean("-inputbar"));
	}

	@Test
	void existingMaterialSendsId() throws Exception {
		JSONObject task = taskOf(UploadRequest.getRequestElement(
				"abcd1234", "P", "Circle", "UEsDB", MaterialType.ggb, null));
		assertEquals("abcd1234", task.getString("id"));
	}

	@Test
	void zeroIdMeansNewMaterial() throws Exception {
		JSONObject task = taskOf(
				UploadRequest.getRequestElement("0", "P", "Circle", "UEsDB", MaterialType.ggb, null));
		assertFalse(task.has("id"));
	}

	@Test
	void notesAndWorksheetsAreUploadedAsApplet() throws Exception {
		assertEquals(
				"applet",
				taskOf(UploadRequest.getRequestElement(null, "P", "Board", "UEsDB", MaterialType.ggs, null))
						.getString("type"));
		assertEquals(
				"ggt",
				taskOf(UploadRequest.getRequestElement(null, "P", "Tool", "UEsDB", MaterialType.ggt, null))
						.getString("type"));
	}

	@Test
	void missingVisibilityDefaultsToPrivate() throws Exception {
		assertEquals(
				"P",
				taskOf(UploadRequest.getRequestElement(
								null, null, "Circle", "UEsDB", MaterialType.ggb, null))
						.getString("visibility"));
		assertEquals(
				"P",
				taskOf(UploadRequest.getRequestElement(null, "", "Circle", "UEsDB", MaterialType.ggb, null))
						.getString("visibility"));
	}

	@Test
	void parentSendsItsKeyAndSettings() throws Exception {
		Material parent = new Material(MaterialType.ggb);
		parent.setSharingKey("abcd1234");
		parent.setShowToolbar(true);
		parent.setShowMenu(true);
		JSONObject task = taskOf(UploadRequest.getRequestElement(
				"abcd1234", "P", "Circle", "UEsDB", MaterialType.ggb, parent));
		assertEquals("abcd1234", task.getString("id"));
		assertEquals("abcd1234", task.getString("parent"));
		JSONObject settings = task.getJSONObject("settings");
		assertTrue(settings.getBoolean("-toolbar"));
		assertTrue(settings.getBoolean("-menubar"));
		assertEquals(parent.getShowInputbar(), settings.getBoolean("-inputbar"));
		assertEquals(parent.getShowResetIcon(), settings.getBoolean("-reseticon"));
		assertEquals(parent.getShiftDragZoom(), settings.getBoolean("-shiftdragzoom"));
		assertEquals(parent.getRightClick(), settings.getBoolean("-rightclick"));
		assertEquals(parent.getLabelDrags(), settings.getBoolean("-labeldrags"));
		assertEquals(parent.getUndoRedo(), settings.getBoolean("-undoredo"));
		assertEquals(parent.getAllowStylebar(), settings.getBoolean("-stylebar"));
		assertEquals(parent.getShowZoomButtons(), settings.getBoolean("-zoombuttons"));
	}

	@Test
	void parentWithoutKeySendsNoParent() throws Exception {
		JSONObject task = taskOf(UploadRequest.getRequestElement(
				null, "P", "Circle", "UEsDB", MaterialType.ggb, new Material(MaterialType.ggb)));
		assertFalse(task.has("id"));
		assertFalse(task.has("parent"));
	}

	@Test
	void requestCarriesApiVersionAndLoginToken() throws Exception {
		JSONObject request = new JSONObject(
						UploadRequest.getRequestElement(null, "P", "Circle", "UEsDB", MaterialType.ggb, null)
								.toJSONString(client))
				.getJSONObject("request");
		assertEquals("1.0.0", request.getString("-api"));
		assertEquals("geogebra", request.getJSONObject("login").getString("-type"));
		assertEquals("token123", request.getJSONObject("login").getString("-token"));
	}

	@Test
	void noRequestWithoutUser() {
		client.setModel(Mockito.mock(AuthenticationModel.class));
		assertNull(UploadRequest.getRequestElement(null, "P", "Circle", "UEsDB", MaterialType.ggb, null)
				.toJSONString(client));
	}

	private JSONObject taskOf(UploadRequest request) throws Exception {
		return new JSONObject(request.toJSONString(client))
				.getJSONObject("request")
				.getJSONObject("task");
	}
}
