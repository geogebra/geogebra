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

package org.geogebra.common.main.save;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import org.geogebra.common.SuiteSubApp;
import org.geogebra.common.exam.BaseExamTestSetup;
import org.geogebra.common.exam.ExamType;
import org.geogebra.common.main.MaterialVisibility;
import org.geogebra.common.move.ggtapi.models.AuthenticationModel;
import org.geogebra.common.move.ggtapi.models.Material;
import org.geogebra.common.move.ggtapi.models.Material.MaterialType;
import org.geogebra.common.move.ggtapi.models.MaterialRestAPI;
import org.geogebra.common.move.ggtapi.models.MaterialUpload;
import org.geogebra.common.move.ggtapi.operations.BackendAPI;
import org.geogebra.common.move.ggtapi.operations.LogInOperation;
import org.geogebra.common.move.ggtapi.requests.MaterialCallbackI;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MaterialSaverTest extends BaseExamTestSetup {

	private static final int USER_ID = 42;
	private static final String BASE64 = "UEsDBBQ=";

	private final TestSavePlatform platform = new TestSavePlatform();
	private final List<MaterialUpload> uploads = new ArrayList<>();
	private final List<Boolean> afterSave = new ArrayList<>();
	private final LogInOperation loginOperation = mock(LogInOperation.class);
	private final BackendAPI uploadApi = mock(BackendAPI.class);
	private final MaterialRestAPI resourcesApi = mock(MaterialRestAPI.class);
	private MaterialCallbackI uploadCallback;
	private List<Material> remoteMaterials = Collections.emptyList();
	private Throwable remoteError;
	private MaterialSaver saver;

	@BeforeEach
	void setupSaver() {
		setupApp(SuiteSubApp.GRAPHING);
		AuthenticationModel model = mock(AuthenticationModel.class);
		when(model.getUserId()).thenReturn(USER_ID);
		when(loginOperation.getModel()).thenReturn(model);
		when(loginOperation.isLoggedIn()).thenReturn(true);
		when(loginOperation.owns(any())).thenCallRealMethod();
		when(loginOperation.getGeoGebraTubeAPI()).thenReturn(uploadApi);
		when(loginOperation.getResourcesAPI()).thenReturn(resourcesApi);
		doAnswer(invocation -> {
					uploads.add(invocation.getArgument(0));
					uploadCallback = invocation.getArgument(1);
					return null;
				})
				.when(uploadApi)
				.uploadMaterial(any(MaterialUpload.class), any());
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
		saver = new MaterialSaver(getApp(), platform);
		saver.setSaveType(MaterialType.ggb);
		saver.setRunAfterSave(afterSave::add);
	}

	// new materials

	@Test
	void firstSaveCreatesMaterial() {
		saver.save("Circle", MaterialVisibility.Shared);

		MaterialUpload upload = onlyUpload();
		assertNull(upload.id());
		assertEquals("Circle", upload.title());
		assertEquals("S", upload.visibility());
		assertEquals(BASE64, upload.base64());
		assertEquals(MaterialType.ggb, upload.type());
		assertEquals(List.of("uploadStarted"), platform.events);
	}

	@Test
	void successfulUploadUpdatesAppState() {
		saver.save("Circle", MaterialVisibility.Shared);
		Material uploaded = material("abcd1234", "Circle", 1000);
		uploadSucceeds(uploaded);

		assertSame(uploaded, getApp().getActiveMaterial());
		assertEquals("abcd1234", getApp().getTubeId());
		assertEquals(1000, getApp().getSyncStamp());
		assertEquals(1000, uploaded.getSyncStamp());
		assertEquals("Circle", getKernel().getConstruction().getTitle());
		assertEquals(
				List.of("uploadStarted", "materialUploaded titleChanged=true", "uploadFinished OK 1000"),
				platform.events);
		assertEquals(List.of(true), afterSave);
	}

	@Test
	void waitingActionRunsOnlyOnce() {
		saver.save("Circle", MaterialVisibility.Shared);
		uploadSucceeds(material("abcd1234", "Circle", 1000));
		saver.runAfterSaveCallback(true);
		assertEquals(List.of(true), afterSave);
	}

	// existing materials

	@Test
	void unchangedTitleUpdatesOpenMaterial() {
		openMaterial(material("abcd1234", "Circle", 1000));
		remoteMaterials = List.of(material("abcd1234", "Circle", 1000));
		saver.save("Circle", MaterialVisibility.Private);

		assertEquals("abcd1234", onlyUpload().id());
		assertEquals("P", onlyUpload().visibility());
		uploadSucceeds(material("abcd1234", "Circle", 1100));
		assertEquals(
				List.of("uploadStarted", "materialUploaded titleChanged=false", "uploadFinished OK 1100"),
				platform.events);
	}

	@Test
	void unchangedTitleUpdatesMaterialWithoutTitleInFile() {
		openMaterial(material("abcd1234", "Circle", 1000));
		getKernel().getConstruction().setTitle(null);
		remoteMaterials = List.of(material("abcd1234", "Circle", 1000));
		saver.save("Circle", MaterialVisibility.Private);

		assertEquals("abcd1234", onlyUpload().id());
	}

	@Test
	void titleOfFileUpdatesMaterialRenamedOnline() {
		openMaterial(material("abcd1234", "Circle", 1000));
		getApp().getActiveMaterial().setTitle("Round");
		remoteMaterials = List.of(material("abcd1234", "Round", 1000));
		saver.save("Circle", MaterialVisibility.Private);

		assertEquals("abcd1234", onlyUpload().id());
	}

	@Test
	void newerOnlineCopyIsReportedAsForked() {
		openMaterial(material("abcd1234", "Circle", 1000));
		remoteMaterials = List.of(material("abcd1234", "Circle", 1050));
		saver.save("Circle", MaterialVisibility.Private);

		assertEquals("abcd1234", onlyUpload().id());
		uploadSucceeds(material("abcd1234", "Circle", 1100));
		assertTrue(platform.events.contains("uploadFinished FORKED 1100"), platform.events::toString);
		assertEquals("abcd1234", getApp().getTubeId());
	}

	@Test
	void deletedOnlineCopyIsCreatedAgain() {
		openMaterial(material("abcd1234", "Circle", 1000));
		remoteMaterials = Collections.emptyList();
		saver.save("Circle", MaterialVisibility.Private);

		assertNull(onlyUpload().id());
	}

	@Test
	void failedCheckOfOnlineCopyUploadsNothing() {
		openMaterial(material("abcd1234", "Circle", 1000));
		remoteError = new Exception("timeout");
		saver.save("Circle", MaterialVisibility.Private);

		assertTrue(uploads.isEmpty());
		assertEquals(List.of("uploadStarted", "remoteCheckFailed"), platform.events);
		assertTrue(afterSave.isEmpty());
	}

	@Test
	void renameCreatesCopy() {
		openMaterial(material("abcd1234", "Circle", 1000));
		saver.save("Ellipse", MaterialVisibility.Private);

		assertNull(onlyUpload().id());
		verify(resourcesApi, never()).getItem(anyString(), any());
		uploadSucceeds(material("efgh5678", "Ellipse", 1100));
		assertTrue(
				platform.events.contains("materialUploaded titleChanged=true"), platform.events::toString);
		assertEquals("efgh5678", getApp().getTubeId());
	}

	@Test
	void retryAfterFailedRenameCreatesCopy() {
		openMaterial(material("abcd1234", "Circle", 1000));
		saver.save("Ellipse", MaterialVisibility.Private);
		uploadCallback.onError(new RuntimeException("network"));
		uploads.clear();
		remoteMaterials = List.of(material("abcd1234", "Circle", 1000));
		saver.save("Ellipse", MaterialVisibility.Private);

		assertNull(onlyUpload().id());
	}

	@Test
	void materialOfOtherUserIsCopied() {
		Material foreign = material("abcd1234", "Circle", 1000);
		foreign.setAuthorId(USER_ID + 1);
		openMaterial(foreign);
		saver.save("Circle", MaterialVisibility.Private);

		assertNull(onlyUpload().id());
		assertNull(foreign.getSharingKey());
	}

	@Test
	void openMaterialIsKeptUntilCopyIsUploaded() {
		openMaterial(material("abcd1234", "Circle", 1000));
		saver.save("Ellipse", MaterialVisibility.Private);

		assertNull(onlyUpload().id());
		assertEquals(
				"abcd1234",
				getApp().getActiveMaterial().getSharingKey(),
				"the open material stays untouched until the upload succeeded");
	}

	@Test
	void saveActiveMaterialKeepsTitleAndVisibility() {
		openMaterial(material("abcd1234", "Circle", 1000));
		getApp().getActiveMaterial().setVisibility("S");
		remoteMaterials = List.of(material("abcd1234", "Circle", 1000));
		List<Boolean> autoSaved = new ArrayList<>();
		saver.saveActiveMaterial(autoSaved::add);

		assertEquals("abcd1234", onlyUpload().id());
		assertEquals("Circle", onlyUpload().title());
		assertEquals("S", onlyUpload().visibility());
		uploadSucceeds(material("abcd1234", "Circle", 1100));
		assertEquals(List.of(true), autoSaved);
	}

	// failures

	@Test
	void failedUploadDropsWaitingAction() {
		saver.save("Circle", MaterialVisibility.Shared);
		uploadCallback.onError(new Exception("timeout"));

		assertEquals("uploadFinished ERROR", platform.events.get(1).substring(0, 20));
		assertTrue(afterSave.isEmpty());
		saver.runAfterSaveCallback(true);
		assertTrue(afterSave.isEmpty(), "the waiting action must be forgotten");
		verify(loginOperation, never()).performTokenLogin();
	}

	@Test
	void failedUpdateDropsWaitingAction() {
		openMaterial(material("abcd1234", "Circle", 1000));
		remoteMaterials = List.of(material("abcd1234", "Circle", 1000));
		saver.save("Circle", MaterialVisibility.Private);
		uploadCallback.onError(new Exception("timeout"));

		assertTrue(afterSave.isEmpty(), "unsaved work must not be discarded");
		assertEquals("abcd1234", getApp().getActiveMaterial().getSharingKey());
	}

	@Test
	void emptyUploadResponseIsAnError() {
		saver.save("Circle", MaterialVisibility.Shared);
		uploadCallback.onLoaded(Collections.emptyList(), null);

		assertEquals("uploadFinished ERROR", platform.events.get(1).substring(0, 20));
		assertTrue(afterSave.isEmpty());
	}

	@Test
	void authenticationErrorRefreshesLogin() {
		saver.save("Circle", MaterialVisibility.Shared);
		uploadCallback.onError(new Exception("unauthorized"));

		verify(loginOperation).performTokenLogin();
	}

	@Test
	void errorWithoutMessageIsHandled() {
		saver.save("Circle", MaterialVisibility.Shared);
		uploadCallback.onError(new Exception());

		assertEquals("uploadFinished ERROR", platform.events.get(1).substring(0, 20));
	}

	// routing

	@Test
	void offlineSaveUploadsNothing() {
		platform.offline = true;
		saver.save("Circle", MaterialVisibility.Shared);

		assertTrue(uploads.isEmpty());
		assertEquals(List.of("offline"), platform.events);
	}

	@Test
	void externalProviderTakesOver() {
		platform.externalProvider = true;
		saver.save("Circle", MaterialVisibility.Shared);

		assertTrue(uploads.isEmpty());
		assertEquals(List.of("externalProvider"), platform.events);
	}

	@Test
	void uploadWaitsForLogin() {
		when(loginOperation.isLoggedIn()).thenReturn(false);
		saver.save("Circle", MaterialVisibility.Shared);
		assertTrue(uploads.isEmpty());
		assertEquals(List.of("requestLogin"), platform.events);

		platform.afterLogin.run();
		assertEquals("Circle", onlyUpload().title());
	}

	// exam

	@Test
	void examSaveGoesToTemporaryStorageOnly() {
		startExamWithMaterial();
		saver.save("Exam file", MaterialVisibility.Shared);

		assertTrue(uploads.isEmpty());
		verify(loginOperation, never()).getGeoGebraTubeAPI();
		assertEquals(List.of("prepareExamMaterial", "examSaveFinished true"), platform.events);
		List<Material> stored = new ArrayList<>(examController.getTempStorage().collectTempMaterials());
		assertEquals(1, stored.size());
		assertEquals("Exam file", stored.get(0).getTitle());
		assertEquals(BASE64, stored.get(0).getBase64());
		assertTrue(getApp().isSaved());
		assertEquals(List.of(true), afterSave);
	}

	@Test
	void examSaveIgnoresNetworkLoginAndProviders() {
		startExamWithMaterial();
		platform.offline = true;
		platform.externalProvider = true;
		when(loginOperation.isLoggedIn()).thenReturn(false);
		saver.save("Exam file", MaterialVisibility.Shared);

		assertEquals(List.of("prepareExamMaterial", "examSaveFinished true"), platform.events);
		assertTrue(uploads.isEmpty());
	}

	@Test
	void examSaveActiveMaterialStaysInExam() {
		startExamWithMaterial();
		getApp().getActiveMaterial().setTitle("Exam file");
		getApp().getActiveMaterial().setSharingKey("abcd1234");
		saver.saveActiveMaterial(null);

		assertTrue(uploads.isEmpty());
		verify(resourcesApi, never()).getItem(anyString(), any());
		assertEquals(1, examController.getTempStorage().collectTempMaterials().size());
	}

	@Test
	void examRenameKeepsBothVersions() {
		startExamWithMaterial();
		saver.save("First", MaterialVisibility.Private);
		saver.save("Second", MaterialVisibility.Private);
		saver.save("Second", MaterialVisibility.Private);

		List<String> titles = new ArrayList<>();
		for (Material material : examController.getTempStorage().collectTempMaterials()) {
			titles.add(material.getTitle());
		}
		assertEquals(List.of("First", "Second"), titles);
	}

	@Test
	void examFilesWithSameTitleDoNotOverwriteEachOther() {
		startExamWithMaterial();
		saver.save("Task", MaterialVisibility.Private);
		getApp().setActiveMaterial(examController.getNewTempMaterial());
		saver.save("Task", MaterialVisibility.Private);

		assertEquals(2, examController.getTempStorage().collectTempMaterials().size());
	}

	@Test
	void explicitExamSaveNeverUploads() {
		// no exam running: an exam-only caller must still not reach the materials platform
		getApp().setActiveMaterial(examController.getNewTempMaterial());
		saver.saveInExam("Exam file");

		assertTrue(uploads.isEmpty());
		assertEquals(1, examController.getTempStorage().collectTempMaterials().size());
		assertEquals(List.of(true), afterSave);
	}

	@Test
	void examSaveWithoutMaterialFails() {
		startExamWithMaterial();
		getApp().setActiveMaterial(null);
		saver.save("Exam file", MaterialVisibility.Private);

		assertEquals(List.of("examSaveFinished false"), platform.events);
		assertEquals(List.of(false), afterSave);
		assertTrue(examController.getTempStorage().collectTempMaterials().isEmpty());
	}

	// dialogs

	@Test
	void dontSaveMarksAppSaved() {
		getApp().setActiveMaterial(new Material(MaterialType.ggb));
		getApp().setUnsaved();
		saver.dontSave();

		assertTrue(getApp().isSaved());
		assertEquals(List.of(true), afterSave);
	}

	@Test
	void cancelWithoutMaterialStopsWaitingAction() {
		saver.cancel();
		assertEquals(List.of(false), afterSave);
	}

	@Test
	void ensureTypeForgetsTemplate() {
		Material template = new Material(MaterialType.ggsTemplate);
		openMaterial(template);
		saver.ensureTypeOtherThan(MaterialType.ggs);
		assertSame(template, getApp().getActiveMaterial());

		saver.ensureTypeOtherThan(MaterialType.ggsTemplate);
		assertNull(getApp().getActiveMaterial());
		assertEquals("", getKernel().getConstruction().getTitle());
	}

	@Test
	void saveTitleSuggestions() {
		List<String> titles = new ArrayList<>();
		saver.updateSaveTitle(titles::add, "Untitled");
		getKernel().getConstruction().setTitle("Circle");
		saver.updateSaveTitle(titles::add, "Untitled");
		getKernel().getConstruction().setTitle("file_12_Circle_1");
		saver.updateSaveTitle(titles::add, "Untitled");

		assertEquals(List.of("Untitled", "Circle", "Circle_1"), titles);
	}

	@Test
	void saveTitleOfForeignMaterialIsCopyTitle() {
		Material foreign = material("abcd1234", "Circle", 1000);
		foreign.setAuthorId(USER_ID + 1);
		openMaterial(foreign);
		List<String> titles = new ArrayList<>();
		saver.updateSaveTitle(titles::add, "Untitled");

		assertEquals(1, titles.size());
		assertNotEquals("Circle", titles.get(0));
		assertTrue(titles.get(0).contains("Circle"), titles::toString);
	}

	// helpers

	private void startExamWithMaterial() {
		examController.prepareExam();
		startExam(ExamType.GENERIC);
		getApp().setActiveMaterial(examController.getNewTempMaterial());
	}

	private void openMaterial(Material material) {
		getApp().setActiveMaterial(material);
		getApp().setSyncStamp(material.getModified());
		getKernel().getConstruction().setTitle(material.getTitle());
	}

	private static Material material(String sharingKey, String title, long modified) {
		Material material = new Material(MaterialType.ggb);
		material.setSharingKey(sharingKey);
		material.setTitle(title);
		material.setModified(modified);
		material.setAuthorId(USER_ID);
		return material;
	}

	private MaterialUpload onlyUpload() {
		assertEquals(1, uploads.size(), "number of uploads");
		return uploads.get(0);
	}

	private void uploadSucceeds(Material uploaded) {
		uploadCallback.onLoaded(List.of(uploaded), null);
	}

	private static final class TestSavePlatform implements SavePlatform {
		private final List<String> events = new ArrayList<>();
		private boolean offline;
		private boolean externalProvider;
		private Runnable afterLogin;

		@Override
		public void getBase64(boolean includeThumbnail, @NonNull Consumer<String> callback) {
			callback.accept(BASE64);
		}

		@Override
		public boolean isOffline() {
			return offline;
		}

		@Override
		public void notifyCannotSaveOffline() {
			events.add("offline");
		}

		@Override
		public boolean saveToExternalProvider() {
			if (externalProvider) {
				events.add("externalProvider");
			}
			return externalProvider;
		}

		@Override
		public void requestLogin(@NonNull Runnable afterLogin) {
			events.add("requestLogin");
			this.afterLogin = afterLogin;
		}

		@Override
		public void notifySavingStarted() {
			events.add("uploadStarted");
		}

		@Override
		public void fillInUploadedMaterial(
				@NonNull Material uploaded, @Nullable Material previous, boolean titleChanged) {
			events.add("materialUploaded titleChanged=" + titleChanged);
		}

		@Override
		public void handleUploadResult(
				@NonNull SaveState state, @NonNull String base64, long modified) {
			events.add("uploadFinished " + state + " " + modified);
		}

		@Override
		public void notifyRemoteCheckFailed() {
			events.add("remoteCheckFailed");
		}

		@Override
		public void fillInExamMaterial(@NonNull Material material) {
			events.add("prepareExamMaterial");
		}

		@Override
		public void notifyExamSaveFinished(boolean success) {
			events.add("examSaveFinished " + success);
		}
	}
}
