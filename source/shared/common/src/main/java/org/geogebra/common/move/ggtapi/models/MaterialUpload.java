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

import org.geogebra.common.move.ggtapi.models.Material.MaterialType;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Everything a backend needs to create or update a material from the currently open
 * construction.
 * @param id sharing key of the material to update, null (or "0") to create a new one
 * @param visibility visibility token ("P", "S" or "O")
 * @param title material title
 * @param base64 base64 encoded file content
 * @param type material type
 * @param multiuser whether the material is shared for multiuser editing
 */
public record MaterialUpload(
		@Nullable String id,
		@Nullable String visibility,
		@NonNull String title,
		@NonNull String base64,
		@Nullable MaterialType type,
		boolean multiuser) {}
