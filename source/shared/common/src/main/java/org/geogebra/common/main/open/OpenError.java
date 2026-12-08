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

import org.geogebra.common.main.MyError.Errors;
import org.jspecify.annotations.NonNull;

/**
 * Reasons why a material could not be opened.
 */
public enum OpenError {
	/** The user is not allowed to see the material. */
	NOT_AUTHORIZED(Errors.NotAuthorized),
	/** The material does not exist or could not be loaded. */
	LOAD_FAILED(Errors.LoadFileFailed);

	private final Errors error;

	OpenError(Errors error) {
		this.error = error;
	}

	/**
	 * @return the error to show to the user
	 */
	public @NonNull Errors getError() {
		return error;
	}
}
