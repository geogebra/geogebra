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

import java.util.List;
import java.util.function.Consumer;

import org.geogebra.common.exam.ExamController;
import org.geogebra.common.kernel.Construction;
import org.geogebra.common.main.App;
import org.geogebra.common.main.MaterialVisibility;
import org.geogebra.common.main.MaterialsManager;
import org.geogebra.common.move.ggtapi.models.Material;
import org.geogebra.common.move.ggtapi.models.Material.MaterialType;
import org.geogebra.common.move.ggtapi.models.MaterialRestAPI;
import org.geogebra.common.move.ggtapi.models.MaterialUpload;
import org.geogebra.common.move.ggtapi.models.Pagination;
import org.geogebra.common.move.ggtapi.operations.LogInOperation;
import org.geogebra.common.move.ggtapi.requests.MaterialCallbackI;
import org.geogebra.common.ownership.GlobalScope;
import org.geogebra.common.util.AsyncOperation;
import org.geogebra.common.util.StringUtil;
import org.geogebra.common.util.debug.Log;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Saves the open construction to temporary exam storage during an exam, otherwise online.
 * Platform specific work is up to the {@link SavePlatform}.
 */
public final class MaterialSaver {

	private final App app;
	private final SavePlatform platform;
	private @Nullable MaterialType saveType;
	private @NonNull String title = "";
	private @Nullable String titleBeforeSave;
	private @Nullable AsyncOperation<Boolean> runAfterSave;
	private @Nullable AsyncOperation<Boolean> autoSaveCallback;

	/**
	 * @param app application
	 * @param platform platform specific parts of saving
	 */
	public MaterialSaver(@NonNull App app, @NonNull SavePlatform platform) {
		this.app = app;
		this.platform = platform;
	}

	/**
	 * Saves the open construction under the given title.
	 * @param newTitle title of the material
	 * @param visibility visibility of the material on the materials platform
	 */
	public void save(@NonNull String newTitle, @NonNull MaterialVisibility visibility) {
		this.title = newTitle;
		if (GlobalScope.isExamActive(app)) {
			storeInExam();
		} else if (platform.isOffline()) {
			platform.notifyCannotSaveOffline();
		} else if (platform.saveToExternalProvider()) {
			Log.debug("SAVE handled by external provider");
		} else if (isLoggedIn()) {
			saveOnline(visibility);
		} else {
			platform.requestLogin(() -> saveOnline(visibility));
		}
	}

	/**
	 * Saves the active material under its current title and visibility. Does nothing if
	 * there is no active material.
	 * @param callback run with {@code true} after the material was saved
	 */
	public void saveActiveMaterial(@Nullable AsyncOperation<Boolean> callback) {
		Material material = app.getActiveMaterial();
		if (material != null) {
			syncIdAndType(material);
			this.autoSaveCallback = callback;
			save(material.getTitle(), MaterialVisibility.value(material.getVisibility()));
		}
	}

	/**
	 * @return title used by the last save
	 */
	public @NonNull String getTitle() {
		return title;
	}

	private boolean isLoggedIn() {
		LogInOperation loginOperation = app.getLoginOperation();
		return loginOperation != null && loginOperation.isLoggedIn();
	}

	// exam

	/**
	 * Saves the open construction into the temporary exam storage, never anywhere else.
	 * {@link #save(String, MaterialVisibility)} does the same while an exam is active; this
	 * is for callers that are exam-only and must not depend on that check.
	 * @param newTitle title of the material
	 */
	public void saveInExam(@NonNull String newTitle) {
		this.title = newTitle;
		storeInExam();
	}

	private void storeInExam() {
		final Material material = app.getActiveMaterial();
		final ExamController examController = GlobalScope.getExamController(app);
		if (material == null || examController == null) {
			finishExamSave(false);
			return;
		}
		platform.getBase64(false, base64 -> {
			boolean success = true;
			try {
				material.setTitle(title);
				material.setBase64(base64);
				platform.fillInExamMaterial(material);
				examController.saveTempMaterial(material);
				app.setSaved();
			} catch (RuntimeException exception) {
				Log.debug(exception);
				success = false;
			}
			finishExamSave(success);
		});
	}

	private void finishExamSave(boolean success) {
		platform.notifyExamSaveFinished(success);
		runAfterSaveCallback(success);
		if (success) {
			runAutoSaveCallback();
		}
	}

	// materials platform

	private void saveOnline(MaterialVisibility visibility) {
		Material activeMaterial = app.getActiveMaterial();
		if (activeMaterial == null) {
			activeMaterial = new Material(saveType);
			app.setActiveMaterial(activeMaterial);
		} else if (!app.getLoginOperation().owns(activeMaterial)) {
			activeMaterial.setSharingKey(null);
		}

		activeMaterial.setVisibility(visibility.getToken());
		upload(activeMaterial, activeMaterial.getVisibility(), activeMaterial.isMultiuser());
	}

	private void syncIdAndType(Material material) {
		app.setTubeId(material.getSharingKeySafe());
		setSaveType(material.getType());
	}

	/**
	 * Uploads the construction. A changed title creates a new material; an unchanged one
	 * updates the open material, after checking if its online copy changed meanwhile.
	 */
	private void upload(
			@NonNull Material activeMaterial, final String visibility, final boolean multiuser) {
		Construction construction = app.getKernel().getConstruction();
		titleBeforeSave = construction.getTitle();
		final boolean titleChanged =
				!title.equals(titleBeforeSave) && !title.equals(activeMaterial.getTitle());
		construction.setTitle(title);
		if (!titleChanged) {
			syncIdAndType(activeMaterial);
		}
		platform.notifySavingStarted();
		platform.getBase64(true, base64 -> {
			if (titleChanged && (isWorksheet() || savedAsTemplate())) {
				Log.debug("SAVE filename changed");
				app.setTubeId(null);
				doUpload(null, visibility, base64, multiuser, false, true);
			} else if (StringUtil.emptyOrZero(app.getTubeId())) {
				Log.debug("SAVE had no Tube ID");
				doUpload(null, visibility, base64, multiuser, false, false);
			} else {
				checkRemoteAndUpload(base64, visibility, multiuser);
			}
		});
	}

	/**
	 * Looks at the online copy before overwriting it: if it is newer than our last sync, the
	 * save is reported as {@link SaveState#FORKED}; if it is gone, a new material is created.
	 */
	private void checkRemoteAndUpload(
			final String base64, final String visibility, final boolean multiuser) {
		MaterialRestAPI api = app.getLoginOperation().getResourcesAPI();
		api.getItem(app.getTubeId(), new MaterialCallbackI() {

			@Override
			public void onLoaded(@NonNull List<Material> result, @Nullable Pagination meta) {
				if (result.size() == 1) {
					Material remote = result.get(0);
					boolean forked = remote.getModified() > app.getSyncStamp();
					if (forked) {
						Log.debug("SAVE MULTIPLE" + remote.getModified() + ":" + app.getSyncStamp());
						app.setTubeId(null);
					}
					doUpload(remote.getSharingKeySafe(), visibility, base64, multiuser, forked, false);
				} else {
					// the material was deleted meanwhile
					app.setTubeId(null);
					doUpload(null, visibility, base64, multiuser, false, false);
				}
			}

			@Override
			public void onError(@Nullable Throwable exception) {
				platform.notifyRemoteCheckFailed();
			}
		});
	}

	private void doUpload(
			@Nullable String id,
			String visibility,
			String base64,
			boolean multiuser,
			boolean forked,
			boolean titleChanged) {
		MaterialUpload upload = new MaterialUpload(id, visibility, title, base64, saveType, multiuser);
		app.getLoginOperation()
				.getGeoGebraTubeAPI()
				.uploadMaterial(upload, new UploadCallback(base64, forked, titleChanged));
	}

	private final class UploadCallback implements MaterialCallbackI {

		private final String base64;
		private final boolean forked;
		private final boolean titleChanged;

		UploadCallback(String base64, boolean forked, boolean titleChanged) {
			this.base64 = base64;
			this.forked = forked;
			this.titleChanged = titleChanged;
		}

		@Override
		public void onLoaded(@NonNull List<Material> result, @Nullable Pagination meta) {
			boolean uploaded = result.size() == 1;
			if (!isWorksheet() && !savedAsTemplate()) {
				platform.handleUploadResult(
						uploaded ? SaveState.OK : SaveState.ERROR, base64, getCurrentTimestamp(app));
				if (uploaded) {
					runAutoSaveCallback();
				}
			} else if (uploaded) {
				onUploaded(result.get(0));
			} else {
				onFailed();
			}
		}

		@Override
		public void onError(@Nullable Throwable exception) {
			String message = exception == null ? null : exception.getMessage();
			Log.error("SAVE Error" + message);
			if (message != null && message.contains("auth")) {
				app.getLoginOperation().performTokenLogin();
			}
			onFailed();
		}

		private void onUploaded(Material uploaded) {
			Material previous = app.getActiveMaterial();
			app.getKernel().getConstruction().setTitle(title);
			// last synchronization is equal to last modified
			app.setSyncStamp(uploaded.getModified());
			uploaded.setSyncStamp(uploaded.getModified());
			app.setTubeId(uploaded.getSharingKeySafe());
			platform.fillInUploadedMaterial(uploaded, previous, titleChanged);
			app.setActiveMaterial(uploaded);
			platform.handleUploadResult(
					forked ? SaveState.FORKED : SaveState.OK, base64, uploaded.getModified());
			// if we got there via file => new, do the file => new now
			runAfterSaveCallback(true);
			runAutoSaveCallback();
		}

		/**
		 * The action waiting for the save (e.g. opening another file) is dropped, so that
		 * unsaved work is not discarded after a failed upload. The construction gets its old
		 * title back, so that saving again with the new title still creates a new material.
		 */
		private void onFailed() {
			app.getKernel().getConstruction().setTitle(titleBeforeSave);
			resetCallback();
			platform.handleUploadResult(SaveState.ERROR, base64, getCurrentTimestamp(app));
		}
	}

	/**
	 * @param app used to get current sync stamp
	 * @return current time in seconds since epoch OR app sync stamp + 1 if bigger (to avoid
	 * problems with system clock)
	 */
	public static long getCurrentTimestamp(@NonNull App app) {
		return Math.max(System.currentTimeMillis() / 1000, app.getSyncStamp() + 1);
	}

	// material type

	/**
	 * @param saveType type the construction should be saved as (e.g. ggb/ggs/ggsTemplate)
	 */
	public void setSaveType(@Nullable MaterialType saveType) {
		this.saveType = saveType;
	}

	/**
	 * @return type the construction should be saved as (e.g. ggb/ggs/ggsTemplate)
	 */
	public @Nullable MaterialType getSaveType() {
		return saveType;
	}

	/**
	 * @return whether the construction is saved as a worksheet or as notes
	 */
	public boolean isWorksheet() {
		return MaterialType.ggb == saveType || MaterialType.ggs == saveType;
	}

	/**
	 * @return whether the construction is saved as a template
	 */
	public boolean savedAsTemplate() {
		return MaterialType.ggsTemplate == saveType;
	}

	/**
	 * Forgets the active material if it has the given type, so that the next save creates
	 * a new material.
	 * @param type type the active material must not have
	 */
	public void ensureTypeOtherThan(@NonNull MaterialType type) {
		Material activeMaterial = app.getActiveMaterial();
		if (activeMaterial != null && activeMaterial.getType() == type) {
			app.getKernel().getConstruction().setTitle(null);
			app.setActiveMaterial(null);
		}
	}

	// actions waiting for the save

	/**
	 * @param runAfterSave action that waits for the save to finish, e.g. opening another
	 * file; gets a flag telling whether it may continue
	 */
	public void setRunAfterSave(@Nullable AsyncOperation<Boolean> runAfterSave) {
		this.runAfterSave = runAfterSave;
	}

	/**
	 * Runs the action that waits for the save, at most once.
	 * @param saved whether the action may continue
	 */
	public void runAfterSaveCallback(boolean saved) {
		if (runAfterSave != null) {
			runAfterSave.callback(saved);
			resetCallback();
		}
	}

	private void runAutoSaveCallback() {
		if (autoSaveCallback != null) {
			autoSaveCallback.callback(true);
			autoSaveCallback = null;
		}
	}

	private void resetCallback() {
		setRunAfterSave(null);
	}

	/**
	 * The user decided not to save: the app counts as saved and the waiting action runs.
	 */
	public void dontSave() {
		app.getAccessibilityAnalyticsContext().reset();
		if (isWorksheet()) {
			app.setSaved();
			// run only if material active/created
			runAfterSaveCallback(app.getActiveMaterial() != null);
		}
	}

	/**
	 * The user cancelled saving.
	 */
	public void cancel() {
		app.getAccessibilityAnalyticsContext().reset();
		if (isWorksheet()) {
			// run only if material active/created
			runAfterSaveCallback(app.getActiveMaterial() != null);
		}
	}

	/**
	 * Suggests a title for the save dialog: the current title, or a "Copy of" title if the
	 * open material belongs to another user.
	 * @param titleConsumer receives the suggested title
	 * @param fallback title to suggest if the construction has none
	 */
	public void updateSaveTitle(@NonNull Consumer<String> titleConsumer, @NonNull String fallback) {
		String consTitle = app.getKernel().getConstruction().getTitle();
		if (StringUtil.empty(consTitle)) {
			titleConsumer.accept(fallback);
			return;
		}
		if (consTitle.startsWith(MaterialsManager.FILE_PREFIX)) {
			consTitle = MaterialsManager.getTitleFromKey(consTitle);
		}
		Material activeMaterial = app.getActiveMaterial();
		if (activeMaterial != null && !app.getLoginOperation().owns(activeMaterial)) {
			consTitle = MaterialRestAPI.getCopyTitle(app.getLocalization(), consTitle);
		}
		titleConsumer.accept(consTitle);
	}
}
