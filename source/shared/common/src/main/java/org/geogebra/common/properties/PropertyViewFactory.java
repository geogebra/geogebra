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

package org.geogebra.common.properties;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import org.geogebra.common.gui.view.probcalculator.ProbabilityCalculatorView;
import org.geogebra.common.kernel.commands.AlgebraProcessor;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoSymbolic;
import org.geogebra.common.kernel.kernelND.GeoElementND;
import org.geogebra.common.main.App;
import org.geogebra.common.main.Localization;
import org.geogebra.common.ownership.GlobalScope;
import org.geogebra.common.ownership.SuiteScope;
import org.geogebra.common.plugin.ScriptType;
import org.geogebra.common.properties.PropertyView.ExpandableList;
import org.geogebra.common.properties.PropertyView.RelatedPropertyViewCollection;
import org.geogebra.common.properties.factory.PropertiesArray;
import org.geogebra.common.properties.impl.distribution.DistributionParameterProperty;
import org.geogebra.common.properties.impl.distribution.DistributionTypeProperty;
import org.geogebra.common.properties.impl.distribution.IntervalProperty;
import org.geogebra.common.properties.impl.distribution.IsCumulativeProperty;
import org.geogebra.common.properties.impl.distribution.ProbabilityResultValuesProperty;
import org.geogebra.common.properties.impl.undo.UndoSavingPropertyObserver;
import org.geogebra.common.properties.util.PropertyArrayValueObserving;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Factory class for creating {@link PropertyView}s.
 */
public class PropertyViewFactory {
	/**
	 * Converts a {@link PropertiesArray} into a list of {@code PropertyView}s.
	 * @param propertiesArray the {@code PropertiesArray} to convert
	 * @return the list of {@code PropertyView}s
	 */
	public static @NonNull List<PropertyView> propertyViewListOf(
			@NonNull PropertiesArray propertiesArray) {
		List<PropertyView> propertyViewList = Arrays.stream(propertiesArray.getProperties())
				.map(PropertyView::of)
				.filter(Objects::nonNull)
				.collect(Collectors.toList());

		// Set ordinal position of expandable lists
		for (int i = 0; i < propertyViewList.size(); i++) {
			PropertyView propertyView = propertyViewList.get(i);
			if (!(propertyView instanceof PropertyView.ExpandableList)) {
				continue;
			}
			PropertyView.ExpandableList expandableList = (PropertyView.ExpandableList) propertyView;

			boolean previousIsExpandableList =
					i > 0 && propertyViewList.get(i - 1) instanceof PropertyView.ExpandableList;
			boolean nextIsExpandableList = i < propertyViewList.size() - 1
					&& propertyViewList.get(i + 1) instanceof PropertyView.ExpandableList;

			if (previousIsExpandableList && !nextIsExpandableList) {
				expandableList.ordinalPosition = PropertyView.ExpandableList.OrdinalPosition.Last;
			} else if (!previousIsExpandableList && nextIsExpandableList) {
				expandableList.ordinalPosition = PropertyView.ExpandableList.OrdinalPosition.First;
			} else if (previousIsExpandableList) {
				expandableList.ordinalPosition = PropertyView.ExpandableList.OrdinalPosition.InBetween;
			} else {
				expandableList.ordinalPosition = PropertyView.ExpandableList.OrdinalPosition.Alone;
			}
		}

		// Convert a single expandable list to it's children
		if (propertyViewList.size() == 1
				&& propertyViewList.get(0) instanceof PropertyView.ExpandableList
				&& ((PropertyView.ExpandableList) propertyViewList.get(0)).getCheckbox() == null) {
			PropertyView.ExpandableList expandableList =
					(PropertyView.ExpandableList) propertyViewList.get(0);
			return expandableList.getItems();
		}

		return propertyViewList;
	}

	/**
	 * Restores the selected tab and expanded groups in a reconstructed property tree.
	 * @param previous previous property tree
	 * @param replacement replacement property tree
	 */
	public static void restorePresentation(
			PropertyView.@NonNull TabbedPageSelector previous,
			PropertyView.@NonNull TabbedPageSelector replacement) {
		String selectedTab = previous.getTabTitles().get(previous.getSelectedTabIndex());
		replacement.setSelectedTabIndex(Math.max(0, replacement.getTabTitles().indexOf(selectedTab)));
		for (int index = 0; index < replacement.getTabTitles().size(); index++) {
			int previousIndex =
					previous.getTabTitles().indexOf(replacement.getTabTitles().get(index));
			if (previousIndex >= 0) {
				restoreExpandableLists(
						replacement.getPageContents(index), previous.getPageContents(previousIndex));
			}
		}
	}

	private static void restoreExpandableLists(
			@NonNull List<PropertyView> replacementViews, @NonNull List<PropertyView> previousViews) {
		for (PropertyView replacementView : replacementViews) {
			for (PropertyView previousView : previousViews) {
				if (replacementView instanceof ExpandableList replacementExpandableList
						&& previousView instanceof ExpandableList previousExpandableList
						&& replacementExpandableList.getTitle().equals(previousExpandableList.getTitle())) {
					replacementExpandableList.setExpanded(previousExpandableList.isExpanded());
					restoreExpandableLists(
							replacementExpandableList.getItems(), previousExpandableList.getItems());
					break;
				} else if (replacementView instanceof RelatedPropertyViewCollection replacementCollection
						&& previousView instanceof RelatedPropertyViewCollection previousCollection
						&& Objects.equals(replacementCollection.getTitle(), previousCollection.getTitle())) {
					restoreExpandableLists(
							replacementCollection.getPropertyViews(), previousCollection.getPropertyViews());
					break;
				}
			}
		}
	}

	/**
	 * Constructs the {@link Property}s for the settings of the elements, connects the
	 * undo manager, and transforms them into a {@code PropertyView} to be displayed.
	 * @param app the active app
	 * @param elements elements whose properties are shown
	 * @param context temporary data shared across reconstruction
	 * @return the {@code PropertyView} containing the settings for the given objects
	 * or {@code null} if the list of elements is empty
	 */
	public static PropertyView.@Nullable TabbedPageSelector propertyViewOfObjectSettings(
			@NonNull App app,
			@NonNull List<GeoElement> elements,
			ObjectSettingsSession.@NonNull Context context) {
		if (elements.isEmpty()) {
			return null;
		}
		String titleKey =
				elements.size() > 1 ? "Selection" : getObjectSettingsTitleKey(elements.get(0));
		String title = app.getLocalization().getMenu(titleKey);
		SuiteScope suiteScope = GlobalScope.getSuiteScope(app);
		assert suiteScope != null : "scope cannot be null";
		boolean jsEnabled = !app.getPlatform().isMobile()
				&& app.getEventDispatcher().availableTypes().contains(ScriptType.JAVASCRIPT);
		List<PropertiesArray> properties = suiteScope.geoElementPropertiesFactory.createProperties(
				app.getKernel().getAlgebraProcessor(),
				app.getLocalization(),
				app.getImageManager(),
				jsEnabled,
				elements,
				context);
		properties.forEach(array -> PropertyArrayValueObserving.addObserver(
				array, new UndoSavingPropertyObserver(app.getUndoManager())));
		return new PropertyView.TabbedPageSelector(title, properties, 0);
	}

	/**
	 * Constructs the {@link Property}s for the settings of the app
	 * and transforms them into a {@code PropertyView} to be displayed.
	 * @param app the current app for which to create the settings
	 * @param propertiesRegistry the {@link PropertiesRegistry}
	 * to be used for registering the newly constructed properties
	 * @param openedFromBurgerMenu whether the app settings were opened from the burger menu's
	 * settings item or from the top bar's gear icon, determining the initially open tab
	 * @return the {@code PropertyView} containing the app settings
	 */
	public static PropertyView.@NonNull TabbedPageSelector propertyViewOfAppSettings(
			@NonNull App app,
			@NonNull PropertiesRegistry propertiesRegistry,
			boolean openedFromBurgerMenu) {
		List<PropertiesArray> propertyArrayList = app.getConfig()
				.createPropertiesFactory()
				.createProperties(app, app.getLocalization(), propertiesRegistry);
		int initialSelectedTabIndex =
				calculateInitialSelectedTabIndex(propertyArrayList, openedFromBurgerMenu);
		return new PropertyView.TabbedPageSelector(
				app.getLocalization().getMenu("Settings"), propertyArrayList, initialSelectedTabIndex);
	}

	/**
	 * Constructs the {@link Property}s for the distribution view and transforms them into a list of
	 * {@code PropertyView} to be displayed.
	 * @param localization the localization to translate property names with
	 * @param algebraProcessor the algebra processor to use for probability result calculations
	 * @param probabilityCalculatorView the backing probability calculator view
	 * @param propertiesRegistry the {@link PropertiesRegistry} to register the properties with
	 * @return the list of {@code PropertyView} to be displayed in the distribution view
	 */
	public static @NonNull List<PropertyView> propertyViewOfDistributionSettings(
			@NonNull Localization localization,
			@NonNull AlgebraProcessor algebraProcessor,
			@NonNull ProbabilityCalculatorView probabilityCalculatorView,
			@NonNull PropertiesRegistry propertiesRegistry) {
		List<Property> properties = List.of(
				new DistributionTypeProperty(localization, probabilityCalculatorView),
				new IsCumulativeProperty(localization, probabilityCalculatorView),
				new IntervalProperty(localization, probabilityCalculatorView),
				new DistributionParameterProperty(
						algebraProcessor, probabilityCalculatorView, localization, 0),
				new DistributionParameterProperty(
						algebraProcessor, probabilityCalculatorView, localization, 1),
				new DistributionParameterProperty(
						algebraProcessor, probabilityCalculatorView, localization, 2),
				new ProbabilityResultValuesProperty(
						localization, algebraProcessor, probabilityCalculatorView));
		properties.forEach(propertiesRegistry::register);
		return properties.stream().map(PropertyView::of).toList();
	}

	/**
	 * Constructs the {@link Property}s for the distribution and parameters and transforms them
	 * into a list of {@code PropertyView} to be displayed.
	 * @param localization the localization to translate property names with
	 * @param algebraProcessor the algebra processor to use for probability result calculations
	 * @param probabilityCalculatorView the backing probability calculator view
	 * @param propertiesRegistry the {@link PropertiesRegistry} to register the properties with
	 * @return the list of {@code PropertyView} to be displayed in the distribution view in classic
	 */
	public static @NonNull List<PropertyView> propertyClassicDistributionParametersSettings(
			@NonNull Localization localization,
			@NonNull AlgebraProcessor algebraProcessor,
			@NonNull ProbabilityCalculatorView probabilityCalculatorView,
			@NonNull PropertiesRegistry propertiesRegistry) {
		List<Property> properties = List.of(
				new DistributionTypeProperty(localization, probabilityCalculatorView),
				new DistributionParameterProperty(
						algebraProcessor, probabilityCalculatorView, localization, 0),
				new DistributionParameterProperty(
						algebraProcessor, probabilityCalculatorView, localization, 1),
				new DistributionParameterProperty(
						algebraProcessor, probabilityCalculatorView, localization, 2));
		properties.forEach(propertiesRegistry::register);
		return properties.stream().map(PropertyView::of).toList();
	}

	/**
	 * Constructs the {@link Property}s for the distribution settings other than distribution and
	 * parameters and transforms them into a list of {@code PropertyView} to be displayed.
	 * @param localization the localization to translate property names with
	 * @param algebraProcessor the algebra processor to use for probability result calculations
	 * @param probabilityCalculatorView the backing probability calculator view
	 * @param propertiesRegistry the {@link PropertiesRegistry} to register the properties with
	 * @return the list of {@code PropertyView} to be displayed in the distribution view in classic
	 */
	public static @NonNull List<PropertyView> propertyClassicDistributionViewSettings(
			@NonNull Localization localization,
			@NonNull AlgebraProcessor algebraProcessor,
			@NonNull ProbabilityCalculatorView probabilityCalculatorView,
			@NonNull PropertiesRegistry propertiesRegistry) {
		List<Property> properties = List.of(
				new IsCumulativeProperty(localization, probabilityCalculatorView),
				new IntervalProperty(localization, probabilityCalculatorView),
				new ProbabilityResultValuesProperty(
						localization, algebraProcessor, probabilityCalculatorView));
		properties.forEach(propertiesRegistry::register);
		return properties.stream().map(PropertyView::of).toList();
	}

	/**
	 * Returns the translation key for an object's settings title, using the chart name
	 * for supported charts and falling back to the object's type name otherwise.
	 * @param geo the object whose settings are shown
	 * @return the menu translation key for the settings title
	 */
	public static @NonNull String getObjectSettingsTitleKey(@NonNull GeoElement geo) {
		GeoElement geoElement = geo;
		if (geoElement instanceof GeoSymbolic geoSymbolic) {
			GeoElementND twinGeo = geoSymbolic.getTwinGeo();
			if (twinGeo == null) {
				return "Settings";
			}
			geoElement = twinGeo.toGeoElement();
		}
		if (geoElement.getParentAlgorithm() != null
				&& geoElement.getParentAlgorithm().getClassName() instanceof Commands command) {
			return switch (command) {
				case BarChart -> "ContextMenu.BarChart";
				case BoxPlot -> "Boxplot";
				case Histogram, HistogramRight -> "Histogram";
				case LineGraph -> "ContextMenu.LineChart";
				case PieChart -> "PieChart";
				default -> geoElement.getTypeString();
			};
		}
		return geoElement.getTypeString();
	}

	private static int calculateInitialSelectedTabIndex(
			List<PropertiesArray> propertiesArrayList, boolean openedFromBurgerMenu) {
		if (openedFromBurgerMenu) {
			return 0;
		}
		for (int index = 0; index < propertiesArrayList.size(); index++) {
			String name = propertiesArrayList.get(index).getRawName();
			if ("DrawingPad".equals(name) || "GraphicsView3D".equals(name)) {
				return index;
			}
		}
		return 0;
	}
}
