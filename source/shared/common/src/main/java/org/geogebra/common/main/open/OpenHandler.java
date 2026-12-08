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

import org.geogebra.common.move.ggtapi.models.Material;
import org.jspecify.annotations.NonNull;

/**
 * The parts of opening a material that depend on the platform or on the caller: reading the
 * file content into the app and reporting errors. Which copy of the material is opened is
 * decided by {@link MaterialOpener}.
 * <p>
 * Methods may be called from the thread that delivered the server response.
 */
public interface OpenHandler {

	/**
	 * Loads the content of the material (its file URL or base64 content) into the app.
	 * @param material material to load, as stored on the materials platform or in the
	 * temporary exam storage
	 */
	void loadContent(@NonNull Material material);

	/**
	 * Called when the material could not be opened.
	 * @param error reason
	 */
	void onOpenFailed(@NonNull OpenError error);

	/**
	 * Gives the platform a chance to open a copy of the material stored on the device instead
	 * of fetching it, e.g. when there is no network connection. Never called during an exam.
	 * @param material material to open
	 * @return whether the platform opens a local copy
	 */
	default boolean loadLocalCopy(@NonNull Material material) {
		return false;
	}

	/**
	 * A fetched material may consist of several items (multi-applet activity).
	 * @return whether the first item should be opened in that case; if not, opening fails
	 */
	default boolean opensFirstOfSeveral() {
		return true;
	}
}
