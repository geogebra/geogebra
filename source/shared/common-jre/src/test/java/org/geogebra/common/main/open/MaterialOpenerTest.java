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

package org.geogebra.common.main.open;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.geogebra.common.SuiteSubApp;
import org.geogebra.common.exam.BaseExamTestSetup;
import org.geogebra.common.exam.ExamType;
import org.geogebra.common.main.MyError.Errors;
import org.geogebra.common.move.ggtapi.models.Material;
import org.geogebra.common.move.ggtapi.models.Material.MaterialType;
import org.geogebra.common.move.ggtapi.models.MaterialRestAPI;
import org.geogebra.common.move.ggtapi.operations.LogInOperation;
import org.geogebra.common.move.ggtapi.requests.MaterialCallbackI;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MaterialOpenerTest extends BaseExamTestSetup {

	private final MaterialRestAPI resourcesApi = mock(MaterialRestAPI.class);
	private final RecordingOpenHandler handler = new RecordingOpenHandler();
	private List<Material> remoteMaterials = Collections.emptyList();
	private Throwable remoteError;
	private MaterialOpener opener;

	@BeforeEach
	void setupOpener() {
		setupApp(SuiteSubApp.GRAPHING);
		LogInOperation loginOperation = mock(LogInOperation.class);
		when(loginOperation.getResourcesAPI()).thenReturn(resourcesApi);
		doAnswer(invocation -> {
					MaterialCallbackI callback = invocation.getArgument(1);
					if (remoteError != null) {
						callback.onError(remoteError);
					} else {
						callback.onLoaded(remoteMaterials, null);
					}
					return null;
				})
				.when(resourcesApi)
				.getItem(anyString(), any());
		getApp().setLoginOperation(loginOperation);
		opener = new MaterialOpener(getApp());
	}

	@Test
	void fetchedMaterialIsLoadedAndSyncStampRemembered() {
		Material remote = material("abcd1234", 1000);
		remoteMaterials = List.of(remote);
		opener.openOnline("abcd1234", handler);

		verify(resourcesApi).getItem(eq("abcd1234"), any());
		assertEquals(List.of(remote), handler.loaded);
		assertEquals(1000, remote.getSyncStamp());
		assertEquals(1000, getApp().getSyncStamp());
		assertTrue(handler.errors.isEmpty());
	}

	@Test
	void firstItemOfActivityIsLoaded() {
		Material first = material("abcd1234", 1000);
		remoteMaterials = List.of(first, material("efgh5678", 1001));
		opener.openOnline("abcd1234", handler);

		assertEquals(1, handler.loaded.size());
		assertSame(first, handler.loaded.get(0));
	}

	@Test
	void activityFailsIfHandlerWantsSingleItem() {
		handler.opensFirstOfSeveral = false;
		remoteMaterials = List.of(material("abcd1234", 1000), material("efgh5678", 1001));
		opener.openOnline("abcd1234", handler);

		assertTrue(handler.loaded.isEmpty());
		assertEquals(List.of(OpenError.LOAD_FAILED), handler.errors);
	}

	@Test
	void missingMaterialFails() {
		opener.openOnline("abcd1234", handler);

		assertTrue(handler.loaded.isEmpty());
		assertEquals(List.of(OpenError.LOAD_FAILED), handler.errors);
	}

	@Test
	void errorsAreMapped() {
		remoteError = new Exception("401 Unauthorized");
		opener.openOnline("abcd1234", handler);
		remoteError = new Exception("timeout");
		opener.openOnline("abcd1234", handler);
		remoteError = new Exception();
		opener.openOnline("abcd1234", handler);

		assertEquals(
				List.of(OpenError.NOT_AUTHORIZED, OpenError.LOAD_FAILED, OpenError.LOAD_FAILED),
				handler.errors);
		assertSame(Errors.NotAuthorized, OpenError.NOT_AUTHORIZED.getError());
		assertSame(Errors.LoadFileFailed, OpenError.LOAD_FAILED.getError());
	}

	@Test
	void listEntryIsFetchedBySharingKey() {
		remoteMaterials = List.of(material("abcd1234", 1000));
		opener.open(material("abcd1234", 900), handler);

		verify(resourcesApi).getItem(eq("abcd1234"), any());
		assertEquals(1, handler.loaded.size());
	}

	@Test
	void localCopyIsPreferredIfPlatformHasOne() {
		handler.hasLocalCopy = true;
		opener.open(material("abcd1234", 900), handler);

		verify(resourcesApi, never()).getItem(anyString(), any());
		assertTrue(handler.loaded.isEmpty());
		assertTrue(handler.errors.isEmpty());
	}

	@Test
	void examOpensStoredMaterialWithoutNetwork() {
		startExam();
		Material stored = material("abcd1234", 900);
		stored.setBase64("UEsDBBQ=");
		handler.hasLocalCopy = true;
		opener.open(stored, handler);

		verify(resourcesApi, never()).getItem(anyString(), any());
		assertEquals(List.of(stored), handler.loaded);
		assertEquals(0, handler.localCopyRequests, "no local files during an exam");
	}

	@Test
	void examNeverFetchesMaterialWithoutContent() {
		startExam();
		opener.open(material("abcd1234", 900), handler);

		verify(resourcesApi, never()).getItem(anyString(), any());
		assertTrue(handler.loaded.isEmpty());
		assertEquals(List.of(OpenError.LOAD_FAILED), handler.errors);
	}

	private void startExam() {
		examController.prepareExam();
		startExam(ExamType.GENERIC);
	}

	private static Material material(String sharingKey, long modified) {
		Material material = new Material(MaterialType.ggb);
		material.setSharingKey(sharingKey);
		material.setModified(modified);
		return material;
	}

	private static final class RecordingOpenHandler implements OpenHandler {
		private final List<Material> loaded = new ArrayList<>();
		private final List<OpenError> errors = new ArrayList<>();
		private boolean hasLocalCopy;
		private boolean opensFirstOfSeveral = true;
		private int localCopyRequests;

		@Override
		public void loadContent(@NonNull Material material) {
			loaded.add(material);
		}

		@Override
		public void onOpenFailed(@NonNull OpenError error) {
			errors.add(error);
		}

		@Override
		public boolean loadLocalCopy(@NonNull Material material) {
			localCopyRequests++;
			return hasLocalCopy;
		}

		@Override
		public boolean opensFirstOfSeveral() {
			return opensFirstOfSeveral;
		}
	}
}
