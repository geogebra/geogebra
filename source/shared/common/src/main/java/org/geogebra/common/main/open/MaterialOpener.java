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

import java.util.List;

import org.geogebra.common.main.App;
import org.geogebra.common.move.ggtapi.models.Material;
import org.geogebra.common.move.ggtapi.models.Pagination;
import org.geogebra.common.move.ggtapi.requests.MaterialCallbackI;
import org.geogebra.common.ownership.GlobalScope;
import org.geogebra.common.util.StringUtil;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Opens materials from temporary exam storage, a copy on the device or online.
 * Loading the content into the app is up to the {@link OpenHandler}.
 */
public final class MaterialOpener {

	private final App app;

	/**
	 * @param app application
	 */
	public MaterialOpener(@NonNull App app) {
		this.app = app;
	}

	/**
	 * Opens the material from its own content during an exam, otherwise from a local copy
	 * if there is one, or online.
	 * @param material material to open
	 * @param handler content loader
	 */
	public void open(@NonNull Material material, @NonNull OpenHandler handler) {
		if (GlobalScope.isExamActive(app)) {
			if (StringUtil.empty(material.getBase64())) {
				handler.onOpenFailed(OpenError.LOAD_FAILED);
			} else {
				handler.loadContent(material);
			}
		} else if (!handler.loadLocalCopy(material)) {
			openOnline(material.getSharingKeySafe(), handler);
		}
	}

	/**
	 * Opens a material online by id.
	 * @param id sharing key or numeric id
	 * @param handler content loader
	 */
	public void openOnline(@NonNull String id, @NonNull OpenHandler handler) {
		app.getLoginOperation().getResourcesAPI().getItem(id, new MaterialCallbackI() {

			@Override
			public void onLoaded(@NonNull List<Material> result, @Nullable Pagination meta) {
				// may be one or more materials (in case of multi-applet activity)
				if (result.isEmpty() || (result.size() > 1 && !handler.opensFirstOfSeveral())) {
					handler.onOpenFailed(OpenError.LOAD_FAILED);
					return;
				}
				Material material = result.get(0);
				// last synchronization is equal to last modified
				material.setSyncStamp(material.getModified());
				app.setSyncStamp(material.getModified());
				handler.loadContent(material);
			}

			@Override
			public void onError(@Nullable Throwable exception) {
				String message = exception == null ? null : exception.getMessage();
				handler.onOpenFailed(
						message != null && message.contains("401")
								? OpenError.NOT_AUTHORIZED
								: OpenError.LOAD_FAILED);
			}
		});
	}
}
