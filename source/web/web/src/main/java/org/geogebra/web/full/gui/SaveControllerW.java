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

package org.geogebra.web.full.gui;

import java.util.function.Consumer;

import org.geogebra.common.main.Localization;
import org.geogebra.common.main.MaterialVisibility;
import org.geogebra.common.main.MyError.Errors;
import org.geogebra.common.main.SaveController;
import org.geogebra.common.main.save.MaterialSaver;
import org.geogebra.common.main.save.SavePlatform;
import org.geogebra.common.main.save.SaveState;
import org.geogebra.common.move.ggtapi.models.Material;
import org.geogebra.common.move.ggtapi.models.Material.MaterialType;
import org.geogebra.common.util.AsyncOperation;
import org.geogebra.common.util.debug.AccessibilityAnalytics;
import org.geogebra.common.util.debug.AccessibilityAnalyticsContext;
import org.geogebra.gwtutil.FileSystemAPI;
import org.geogebra.web.full.gui.dialog.DialogManagerW;
import org.geogebra.web.full.gui.util.SaveDialogI;
import org.geogebra.web.full.main.FileManager;
import org.geogebra.web.full.move.googledrive.operations.GoogleDriveOperationW;
import org.geogebra.web.full.util.SaveCallback;
import org.geogebra.web.html5.main.AppW;
import org.geogebra.web.html5.util.StringConsumer;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import jsinterop.base.JsPropertyMap;

/**
 * Web side of material saving. What to save where is decided by the shared
 * {@link MaterialSaver}; this class adds what only the browser can do: dialogs, the local
 * file picker, Google Drive, local fallback copies and user feedback.
 *
 * @author laszlo
 *
 */
public final class SaveControllerW implements SaveController, SavePlatform {

	private final AppW app;
	private final Localization loc;
	private final MaterialSaver saver;
	private SaveListener listener = null;

	private final LocalSaveOptions localSaveOptions;

	/**
	 * Constructor
	 *
	 * @param app
	 *            The application.
	 */
	public SaveControllerW(AppW app) {
		this.app = app;
		loc = app.getLocalization();
		localSaveOptions = new LocalSaveOptions(app);
		saver = new MaterialSaver(app, this);
	}

	@Override
	public void saveActiveMaterial(AsyncOperation<Boolean> autoSaveCB) {
		this.listener = null;
		saver.saveActiveMaterial(autoSaveCB);
	}

	@Override
	public void ensureTypeOtherThan(MaterialType type) {
		saver.ensureTypeOtherThan(type);
	}

	@Override
	public void showDialogIfNeeded(AsyncOperation<Boolean> saveCallback, boolean addTempCheckBox) {
		app.getShareController().setAssign(false);
		SaveDialogI saveDialog = ((DialogManagerW) app.getDialogManager()).getSaveCheckDialog();
		showDialogIfNeeded(saveCallback, !app.isSaved(), true, addTempCheckBox);

		if (!addTempCheckBox) {
			saveDialog.setDiscardMode();
		}
	}

	@Override
	public void showLocalSaveDialog(Runnable afterSave) {
		logSaveDialogShownIfNeeded();
		if (!FileSystemAPI.isSupported()) {
			app.getFileManager().export(app);
			logSaveCompleted();
			return;
		}

		JsPropertyMap<Object> options = localSaveOptions.asPropertyMap();

		FileSystemAPI.showSaveFilePicker(options).then(handle -> {
			((FileManager) app.getFileManager()).saveAs(handle, () -> {
				afterSave.run();
				logSaveCompleted();
			});
			return null;
		});
	}

	/**
	 * @param runnable
	 *         callback gets true if save happened
	 * @param needed
	 *         whether to show the dialog
	 * @param doYouWantSaveChanges
	 *         true if doYouWantToSaveYourChanges should be shown
	 * @param addTempCheckBox
	 *         true if checkbox should be visible
	 */
	public void showDialogIfNeeded(
			final AsyncOperation<Boolean> runnable,
			boolean needed,
			boolean doYouWantSaveChanges,
			boolean addTempCheckBox) {
		if (needed && !app.getLAF().isEmbedded()) {
			final Material oldActiveMaterial = app.getActiveMaterial();
			final String oldTitle = app.getKernel().getConstruction().getTitle();
			ensureTypeOtherThan(Material.MaterialType.ggsTemplate);
			setRunAfterSave(saved -> {
				if (!saved) {
					app.setActiveMaterial(oldActiveMaterial);
					app.getKernel().getConstruction().setTitle(oldTitle);
				}
				runnable.callback(saved);
			});
			DialogManagerW dm = (DialogManagerW) app.getDialogManager();
			logSaveDialogShownIfNeeded();
			if (doYouWantSaveChanges) {
				dm.getSaveCheckDialog().show();
			} else {
				dm.getSaveDialog(addTempCheckBox).show();
			}
		} else {
			setRunAfterSave(null);
			runnable.callback(true);
		}
	}

	private void logSaveDialogShownIfNeeded() {
		AccessibilityAnalyticsContext context = app.getAccessibilityAnalyticsContext();
		if (context.isSaveDialogShown()) {
			return;
		}
		if (AccessibilityAnalytics.Value.UNSET.equals(context.getFlow())) {
			context.setFlow(AccessibilityAnalytics.Value.DIRECT);
		}
		context.markSaveDialogShown();
		AccessibilityAnalytics.logSaveShown(context.getTrigger(), context.getFlow());
	}

	private void logSaveCompleted() {
		AccessibilityAnalyticsContext context = app.getAccessibilityAnalyticsContext();
		if (context.isSaveDialogShown()) {
			AccessibilityAnalytics.logSaveCompleted(context.getTrigger(), context.getFlow());
			context.resetSave();
		}
	}

	@Override
	public void saveAs(String name, MaterialVisibility visibility, SaveListener l) {
		this.listener = l;
		saver.save(name, visibility);
	}

	/**
	 * Saves into the temporary exam storage only.
	 * @param name material title
	 * @param afterSave run when saving is finished, successful or not
	 */
	public void saveInExam(String name, Runnable afterSave) {
		this.listener = null;
		saver.setRunAfterSave(saved -> {
			if (afterSave != null) {
				afterSave.run();
			}
		});
		saver.saveInExam(name);
	}

	private void hideListener() {
		if (listener != null) {
			listener.hide();
		}
	}

	// SavePlatform

	@Override
	public void getBase64(boolean includeThumbnail, @NonNull Consumer<String> callback) {
		if (includeThumbnail) {
			StringConsumer handler = callback::accept;
			app.getGgbApi().getBase64(true, handler);
		} else {
			callback.accept(app.getGgbApi().getBase64());
		}
	}

	@Override
	public boolean isOffline() {
		return app.isOffline();
	}

	@Override
	public void notifyCannotSaveOffline() {
		app.getToolTipManager().showBottomMessage(loc.getMenu("phone_loading_materials_offline"), app);
		showLocalSaveDialog(() -> {});
	}

	@Override
	public boolean saveToExternalProvider() {
		if (app.getFileManager().getFileProvider() == Material.Provider.GOOGLE) {
			uploadToDrive();
			return true;
		}
		return false;
	}

	@Override
	public void requestLogin(@NonNull Runnable afterLogin) {
		app.getGuiManager().listenToLogin(afterLogin);
		app.getLoginOperation().showLoginDialog();
	}

	@Override
	public void notifySavingStarted() {
		app.getToolTipManager().showBottomMessage(loc.getMenu("Saving"), app);
		hideListener();
	}

	@Override
	public void fillInUploadedMaterial(
			@NonNull Material uploaded, @Nullable Material previous, boolean titleChanged) {
		uploaded.setThumbnailBase64(app.getGgbApi().getThumbnailDataURL());
		app.updateMaterialURL(uploaded);
	}

	/**
	 * Keeps a local copy where the platform needs one (offline platform, or when the upload
	 * failed), then marks the app saved and informs the user.
	 */
	@Override
	public void handleUploadResult(@NonNull SaveState state, @NonNull String base64, long modified) {
		FileManager fileManager = (FileManager) app.getFileManager();
		if (isWorksheet()
				&& (fileManager.shouldKeep(0)
						|| fileManager.isOfflinePlatform()
						|| state == SaveState.ERROR)) {
			app.getKernel().getConstruction().setTitle(saver.getTitle());
			fileManager.saveFile(base64, modified, new SaveCallback(app, state));
		} else {
			SaveCallback.onSaved(app, state, false);
		}
		hideListener();
	}

	@Override
	public void notifyRemoteCheckFailed() {
		app.showError(Errors.SaveFileFailed);
	}

	@Override
	public void fillInExamMaterial(@NonNull Material material) {
		material.setThumbnailBase64(app.getGgbApi().getThumbnailDataURL());
	}

	@Override
	public void notifyExamSaveFinished(boolean success) {
		String message = success ? loc.getMenu("SavedSuccessfully") : loc.getError("SaveFileFailed");
		app.getToolTipManager().showBottomMessage(message, app);
		hideListener();
	}

	// Google Drive

	private void uploadToDrive() {
		app.getToolTipManager().showBottomMessage(loc.getMenu("Saving"), app);
		app.getGoogleDriveOperation().afterLogin(this::doUploadToDrive);
	}

	/**
	 * GoogleDrive upload
	 *
	 */
	void doUploadToDrive() {
		String saveName = saver.getTitle();
		String prefix = ".ggb";
		if (!saveName.endsWith(prefix)) {
			app.getKernel().getConstruction().setTitle(saveName);
			saveName += prefix;
		} else {
			app.getKernel()
					.getConstruction()
					.setTitle(saveName.substring(0, saveName.length() - prefix.length()));
		}
		StringConsumer callback = ((GoogleDriveOperationW) app.getGoogleDriveOperation())
				.getPutFileCallback(saveName, "GeoGebra", getSaveType() == MaterialType.ggb);
		app.getGgbApi().getBase64(true, callback);
	}

	// delegated to the shared logic

	@Override
	public boolean isWorksheet() {
		return saver.isWorksheet();
	}

	@Override
	public void setSaveType(MaterialType saveType) {
		saver.setSaveType(saveType);
	}

	@Override
	public MaterialType getSaveType() {
		return saver.getSaveType();
	}

	@Override
	public boolean savedAsTemplate() {
		return saver.savedAsTemplate();
	}

	@Override
	public void runAfterSaveCallback(boolean activeMaterial) {
		saver.runAfterSaveCallback(activeMaterial);
	}

	@Override
	public void dontSave() {
		saver.dontSave();
	}

	@Override
	public void cancel() {
		saver.cancel();
	}

	@Override
	public void setRunAfterSave(AsyncOperation<Boolean> runAfterSave) {
		saver.setRunAfterSave(runAfterSave);
	}

	@Override
	public void updateSaveTitle(Consumer<String> title, String fallback) {
		saver.updateSaveTitle(title, fallback);
	}
}
