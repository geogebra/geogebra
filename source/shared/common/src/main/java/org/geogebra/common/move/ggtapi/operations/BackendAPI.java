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

package org.geogebra.common.move.ggtapi.operations;

import org.geogebra.common.move.ggtapi.models.ClientInfo;
import org.geogebra.common.move.ggtapi.models.GeoGebraTubeUser;
import org.geogebra.common.move.ggtapi.models.Material;
import org.geogebra.common.move.ggtapi.models.MaterialUpload;
import org.geogebra.common.move.ggtapi.requests.MaterialCallbackI;
import org.jspecify.annotations.NonNull;

/**
 * Common interface for backend connectors.
 */
public interface BackendAPI {

	/**
	 * TODO get this from somewhere else, makes only sense for Tube API
	 *
	 * @return login API url
	 */
	String getLoginUrl();

	/**
	 * Set properties of user from JSON.
	 *
	 * @param user
	 *            user object
	 * @param loadLastUser
	 *            JSON encoded user data
	 * @return success
	 */
	boolean parseUserDataFromResponse(GeoGebraTubeUser user, String loadLastUser);

	/**
	 * Sends a request to the GeoGebraTube API to check if the login token which
	 * is defined in the specified GeoGebraTubeUser is valid.
	 *
	 * @param user
	 *            The user that should be authorized.
	 * @param logInOperation
	 *            login operation
	 * @param automatic
	 *            true if automatic
	 */
	void authorizeUser(GeoGebraTubeUser user, LogInOperation logInOperation, boolean automatic);

	/**
	 * @param clientInfo
	 *            client information
	 */
	void setClient(ClientInfo clientInfo);

	/**
	 * @return whether availability check was done
	 */
	boolean isCheckDone();

	/**
	 * @param lang
	 *            user language
	 * @param token
	 *            login token
	 */
	void setUserLanguage(String lang, String token);

	/**
	 * TODO only makes sense for Tube API, get it from somewhere else
	 *
	 * @return base URL
	 */
	String getUrl();

	/**
	 * Log user out.
	 *
	 * @param token
	 *            login token
	 */
	void logout(String token);

	/**
	 * Uploads a local saved file (web - localStorage; touch - device) to ggt
	 *
	 * @param mat
	 *            {@link Material}
	 * @param cb
	 *            {@link MaterialCallbackI}
	 */
	void uploadLocalMaterial(Material mat, MaterialCallbackI cb);

	/**
	 * Uploads the currently open construction.
	 * @param upload what to upload
	 * @param cb called with the created or updated material, or with the error
	 */
	void uploadMaterial(@NonNull MaterialUpload upload, @NonNull MaterialCallbackI cb);

	/**
	 * @return whether anonymous user can open shared links
	 */
	boolean anonymousOpen();
}
