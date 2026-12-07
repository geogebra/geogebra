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

package org.geogebra.common.main;

import org.geogebra.editor.share.util.SumProductHelper;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

/**
 * Internal (preview) features that are visible only in test builds.
 *
 * @apiNote When an internal feature is released, the corresponding enum case has to be removed,
 * together with any if/guard statements.
 */
public enum PreviewFeature {
	ALL_LANGUAGES,
	RESOURCES_API_BETA,
	IMPLICIT_SURFACES,
	/** APPS-5763 */
	IMPLICIT_PLOTTER,
	/** SolveQuartic in CAS GGB-1635 */
	SOLVE_QUARTIC,
	/** TRAC-4845 */
	LOG_AXES,
	/** GGB-2255 */
	GEOMETRIC_DISCOVERY,
	/** APPS-5641 */
	IB_EXAM,
	/**
	 * MOW-1935
	 */
	STICKY_NOTES,
	/** APPS-8121 */
	MATH_TEMPLATES,
	/** APPS-8112 two fingers navigate the Graphics View while a tool is active */
	TWO_FINGER_NAVIGATION_WITH_TOOLS;

	// The editor can't access preview features; remove this with MATH_TEMPLATES (APPS-8194)
	static {
		SumProductHelper.setTemplatesEnabled(MATH_TEMPLATES::isAvailable);
	}

	/**
	 * Global flag to activate preview features.
	 *
	 * @apiNote Set the {@code true} at run time (early in the app startup code) to enable
	 * preview features in test builds.
	 */
	@SuppressFBWarnings("MS_PKGPROTECT")
	public static boolean enablePreviewFeatures = false;

	/**
	 * Whether a preview feature is enabled (the default), or not. The latter case can be used
	 * during development, i.e., when an internal feature is being worked on, but not yet considered
	 * ready for internal preview.
	 */
	private final boolean isEnabled;

	PreviewFeature() {
		this(true);
	}

	PreviewFeature(boolean isEnabled) {
		this.isEnabled = isEnabled;
	}

	/**
	 * Enables preview features. May be called at startup.
	 */
	public static void setPreviewFeaturesEnabled(boolean enabled) {
		enablePreviewFeatures = enabled;
	}

	/**
	 * Same as {@code previewFeature.isAvailable()}.
	 */
	public static boolean isAvailable(PreviewFeature previewFeature) {
		return previewFeature.isAvailable();
	}

	/**
	 * Checks whether this preview feature is available.
	 * @return {@code true} iff the preview feature's {@code isEnabled} flag is {@code true} and
	 * {@link #enablePreviewFeatures} is {@code true} as well; {@code false} otherwise.
	 */
	public boolean isAvailable() {
		return enablePreviewFeatures && isEnabled;
	}
}
