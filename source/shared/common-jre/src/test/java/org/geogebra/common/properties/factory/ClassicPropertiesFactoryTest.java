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

package org.geogebra.common.properties.factory;

import static org.geogebra.common.properties.factory.DefaultPropertiesFactoryTest.getNames;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.List;

import org.geogebra.common.ownership.GlobalScope;
import org.geogebra.common.properties.PropertyCollection;
import org.geogebra.test.BaseAppTestSetup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ClassicPropertiesFactoryTest extends BaseAppTestSetup {

	@BeforeEach
	void setup() {
		setupClassicApp();
		GlobalScope.registerNewSuiteScope().registerApp(getApp());
	}

	@Test
	void testGraphicsPropertiesWithAlgebraClosed() {
		List<PropertiesArray> props =
				new ClassicPropertiesFactory().createProperties(getApp(), getApp().getLocalization(), null);
		assertEquals(3, props.size());
		assertEquals(
				List.of("Language", "Rounding", "Coordinates", "Angle Unit", "Font Size"),
				getNames(props.get(0)));
		assertEquals(List.of("Sort by", "Display", "Auxiliary Objects"), getNames(props.get(1)));
		assertEquals(
				List.of(
						"GraphicsActionsPropertyCollection",
						"Grid",
						"Axes",
						"Dimensions",
						"xAxis",
						"yAxis",
						"Advanced"),
				getNames(props.get(2)));
		PropertyCollection<?> coll =
				assertInstanceOf(PropertyCollection.class, props.get(2).getProperties()[6]);
		assertEquals(
				List.of(
						"Background Color",
						"Right Angle Style",
						"Point Capturing",
						"Object Labels",
						"Tooltips",
						"Show Mouse Coordinates",
						"NavigationBarPropertiesCollection"),
				getNames(new PropertiesArray("", getApp().getLocalization(), coll.getProperties())));
	}
}
