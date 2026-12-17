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

package org.geogebra.common.ownership;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.geogebra.common.SuiteSubApp;
import org.geogebra.common.exam.ExamController;
import org.geogebra.common.gui.colorpicker.ColorHistory;
import org.geogebra.common.main.App;
import org.geogebra.common.properties.PropertyValueObserver;
import org.geogebra.common.properties.ValuedProperty;
import org.geogebra.common.properties.factory.GeoElementPropertiesFactory;
import org.geogebra.common.properties.impl.general.LanguageProperty;
import org.geogebra.common.restrictions.RestrictionsController;
import org.jspecify.annotations.NonNull;

import com.google.j2objc.annotations.Property;

/**
 * Every Suite app (or standalone app like Graphing, Geometry, etc) has one {@code SuiteScope},
 * which it sets up by calling {@link GlobalScope#registerNewSuiteScope()} early during host app
 * startup.
 *
 * The Suite app is expected to register any {@link App} instances it creates with its
 * {@link SuiteScope}. (Sub-)apps can then look up the {@link SuiteScope} via
 * {@link GlobalScope#getSuiteScope(App)}.
 */
public final class SuiteScope implements PropertyValueObserver {

	@Property
	public final @NonNull GeoElementPropertiesFactory geoElementPropertiesFactory =
			new GeoElementPropertiesFactory();

	@Property
	public final @NonNull RestrictionsController restrictionsController =
			new RestrictionsController();

	@Property
	public final @NonNull ExamController examController = new ExamController(restrictionsController);

	@Property
	public final @NonNull ColorHistory colorHistory = new ColorHistory();

	final Set<App> apps = new HashSet<>();
	private final Map<App, LanguageProperty> languageProperties = new HashMap<>();
	private boolean synchronizingLanguage;
	private boolean fileFeaturesEnabled = true;

	/**
	 * Prevent instantiation outside package.
	 */
	SuiteScope() {
		examController.addListener(colorHistory);
	}

	/**
	 * Register an app instance with this suite scope. It's Ok to register an app instance more
	 * than once, subsequent registrations of the same app instance will have no effect.
	 * @param app An app instance.
	 */
	public void registerApp(App app) {
		if (apps.add(app)) {
			examController.addListener(app.appScope.inputBarHelpViewModel);
		}
	}

	/**
	 * @return The list of enabled (not-disabled) {@link SuiteSubApp}s in case an exam is
	 * currently active, or a list of all {@code SuiteSubApp} values otherwise.
	 */
	public @NonNull List<SuiteSubApp> getEnabledSubApps() {
		if (examController.isExamActive()) {
			return SuiteSubApp.availableValues().stream()
					.filter(subApp -> !restrictionsController.isDisabledSubApp(subApp))
					.collect(Collectors.toList());
		}
		return SuiteSubApp.availableValues();
	}

	/**
	 * @return Whether the file features are enabled: signing in, opening files from and saving
	 * files to GeoGebra, and sharing files. Enabled by default.
	 */
	public boolean isFileFeaturesEnabled() {
		return fileFeaturesEnabled;
	}

	/**
	 * Enable or disable the file features (see {@link #isFileFeaturesEnabled()}). The host app
	 * must set this during startup, before creating any UI that offers file features.
	 * @apiNote Currently only used by the native apps; web uses the {@code enableFileFeatures}
	 * applet parameter.
	 * @param fileFeaturesEnabled Whether to enable the file features.
	 */
	public void setFileFeaturesEnabled(boolean fileFeaturesEnabled) {
		this.fileFeaturesEnabled = fileFeaturesEnabled;
	}

	/**
	 * Get the language property for an app. This property will be synchronized with language
	 * changes in other apps, to keep them all aligned.
	 * @param app An app.
	 * @return The language property for this app.
	 */
	public @NonNull LanguageProperty getLanguageProperty(App app) {
		LanguageProperty languageProperty = languageProperties.get(app);
		if (languageProperty == null) {
			languageProperty = new LanguageProperty(app, app.getLocalization());
			languageProperty.addValueObserver(this);
			languageProperties.put(app, languageProperty);
		}
		return languageProperty;
	}

	// -- PropertyValueObserver --

	@Override
	public void onDidSetValue(ValuedProperty property) {
		if (synchronizingLanguage || !(property instanceof LanguageProperty incomingProperty)) {
			return;
		}
		synchronizingLanguage = true;
		try {
			String language = incomingProperty.getValue();
			// Updating another calculator's language calls onDidSetValue again.
			// The synchronizingLanguage guard prevents those callbacks from starting another loop.
			for (LanguageProperty languageProperty : languageProperties.values()) {
				if (property != languageProperty) {
					languageProperty.setValue(language);
				}
			}
		} finally {
			synchronizingLanguage = false;
		}
	}
}
