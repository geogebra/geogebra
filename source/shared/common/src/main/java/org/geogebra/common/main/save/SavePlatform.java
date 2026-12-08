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

import java.util.function.Consumer;

import org.geogebra.common.move.ggtapi.models.Material;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * The parts of saving that depend on the platform: serializing the construction, user
 * feedback, login UI and local storage. Everything else is decided by {@link MaterialSaver}.
 * <p>
 * Methods may be called from whichever thread started the save or delivered the server
 * response; implementations switch threads themselves where they need to.
 */
public interface SavePlatform {

	/**
	 * Serializes the current construction.
	 * @param includeThumbnail whether the archive should contain the thumbnail image
	 * @param callback receives the base64 encoded file; may be called before this method
	 * returns or later
	 */
	void getBase64(boolean includeThumbnail, @NonNull Consumer<String> callback);

	/**
	 * @return whether there is no network connection
	 */
	boolean isOffline();

	/**
	 * Tells the user that saving online is not possible without network connection. May
	 * offer saving to a local file instead.
	 */
	void notifyCannotSaveOffline();

	/**
	 * Saves to a storage provider the platform handles on its own (e.g. a cloud drive), if
	 * that provider is selected.
	 * @return whether the platform took over the save
	 */
	default boolean saveToExternalProvider() {
		return false;
	}

	/**
	 * Asks the user to sign in before the upload can start.
	 * @param afterLogin continues the save; to be run once the user is signed in
	 */
	void requestLogin(@NonNull Runnable afterLogin);

	/**
	 * Tells the user that saving started, e.g. with a progress message.
	 */
	void notifySavingStarted();

	/**
	 * Adds what only the platform knows (thumbnail, local file link) to the uploaded
	 * material and updates whatever refers to the open material (e.g. the address bar).
	 * Called before the uploaded material becomes the active one.
	 * @param uploaded material as returned by the server
	 * @param previous material that was active when the save started
	 * @param titleChanged whether the user saved under a new title
	 */
	void fillInUploadedMaterial(
			@NonNull Material uploaded, @Nullable Material previous, boolean titleChanged);

	/**
	 * Marks the app as saved, keeps a local copy if the platform needs one, and tells the
	 * user the result of the upload.
	 * @param state outcome
	 * @param base64 the serialized construction that was (or should have been) uploaded
	 * @param modified modification timestamp of the saved material in seconds; a fresh local
	 * timestamp if the upload failed
	 */
	void handleUploadResult(@NonNull SaveState state, @NonNull String base64, long modified);

	/**
	 * Tells the user that the online copy could not be checked for changes. Nothing was
	 * uploaded.
	 */
	void notifyRemoteCheckFailed();

	/**
	 * Adds what only the platform knows (e.g. thumbnail) to a material before it goes to
	 * the temporary exam storage.
	 * @param material material about to be stored
	 */
	void fillInExamMaterial(@NonNull Material material);

	/**
	 * Tells the user whether saving into the temporary exam storage succeeded.
	 * @param success whether the material was stored
	 */
	void notifyExamSaveFinished(boolean success);
}
