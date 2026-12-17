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

package org.geogebra.common.gui.menu.impl;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInRelativeOrder;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.in;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;

import org.geogebra.common.GeoGebraConstants;
import org.geogebra.common.SuiteSubApp;
import org.geogebra.common.gui.menu.Action;
import org.geogebra.common.gui.menu.DrawerMenu;
import org.geogebra.common.gui.menu.DrawerMenuFactory;
import org.geogebra.common.gui.menu.Icon;
import org.geogebra.common.gui.menu.MenuItem;
import org.geogebra.common.gui.menu.MenuItemGroup;
import org.geogebra.common.move.ggtapi.models.AuthenticationModel;
import org.geogebra.common.move.ggtapi.operations.LogInOperation;
import org.geogebra.test.BaseAppTestSetup;
import org.hamcrest.CoreMatchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.Mockito;

class DefaultDrawerMenuFactoryTest extends BaseAppTestSetup {

	private LogInOperation logInOperation;

	@BeforeEach
	void setupDefaultDrawerMenuFactoryTest() {
		AuthenticationModel baseModel = Mockito.mock(AuthenticationModel.class, Answers.RETURNS_MOCKS);
		logInOperation = Mockito.mock(LogInOperation.class, Answers.CALLS_REAL_METHODS);
		logInOperation.setModel(baseModel);
	}

	@Test
	void testGraphingWebLoggedOut() {
		setupGraphingApp();
		Mockito.when(logInOperation.isLoggedIn()).thenReturn(false);
		DefaultDrawerMenuFactory factory = new DefaultDrawerMenuFactory(
				GeoGebraConstants.Platform.WEB, GeoGebraConstants.Version.GRAPHING, logInOperation);
		assertBasicProperties(factory, 3, 8, 2, 1);
	}

	@Test
	void testGraphingWebLoggedIn() {
		setupGraphingApp();
		Mockito.when(logInOperation.isLoggedIn()).thenReturn(true);
		DefaultDrawerMenuFactory factory = new DefaultDrawerMenuFactory(
				GeoGebraConstants.Platform.WEB, GeoGebraConstants.Version.GRAPHING, logInOperation);
		assertBasicProperties(factory, 3, 8, 2, 2);
	}

	@Test
	void testScientificIosExam() {
		setupApp(SuiteSubApp.SCIENTIFIC);
		DefaultDrawerMenuFactory factory = new DefaultDrawerMenuFactory(
				GeoGebraConstants.Platform.IOS, GeoGebraConstants.Version.SCIENTIFIC, null, true);
		assertBasicProperties(factory, 2, 2, 2);
	}

	@Test
	void testGraphingIosExam() {
		setupGraphingApp();
		DefaultDrawerMenuFactory factory = new DefaultDrawerMenuFactory(
				GeoGebraConstants.Platform.IOS, GeoGebraConstants.Version.GRAPHING, null, true);
		assertBasicProperties(factory, 2, 5, 2);
	}

	@Test
	void testGraphingAndroidLoggedOutExam() {
		setupGraphingApp();
		Mockito.when(logInOperation.isLoggedIn()).thenReturn(false);
		DrawerMenuFactory factory = new DefaultDrawerMenuFactory(
				GeoGebraConstants.Platform.ANDROID,
				GeoGebraConstants.Version.GRAPHING,
				logInOperation,
				true);
		assertBasicProperties(factory, 3, 6, 2, 1);
	}

	@Test
	void testScientificWeb() {
		setupApp(SuiteSubApp.SCIENTIFIC);
		DrawerMenuFactory factory = new DefaultDrawerMenuFactory(
				GeoGebraConstants.Platform.WEB, GeoGebraConstants.Version.SCIENTIFIC, null);
		assertBasicProperties(factory, 2, 1, 2);
	}

	private void assertBasicProperties(
			DrawerMenuFactory factory, int numberOfGroups, int... subgroupItemCounts) {
		DrawerMenu menu = factory.createDrawerMenu(getApp());
		assertNotNull(menu.getTitle());
		List<MenuItemGroup> groups = menu.getMenuItemGroups();
		assertEquals(numberOfGroups, groups.size());
		for (int i = 0; i < subgroupItemCounts.length; i++) {
			MenuItemGroup group = groups.get(i);
			List<MenuItem> menuItems = group.getMenuItems();
			assertEquals(subgroupItemCounts[i], menuItems.size());
			for (MenuItem menuItem : menuItems) {
				assertNotNull(menuItem.getIcon());
				assertNotNull(menuItem.getLabel());
			}
		}
	}

	@Test
	void testEnableFileFeatureDisabled() {
		setupGraphingApp();
		Action[] fileFeatureEnabledActions = {
			Action.SHOW_SEARCH_VIEW, Action.SAVE_FILE, Action.SHARE_FILE, Action.SIGN_IN, Action.SIGN_OUT
		};
		DrawerMenuFactory factory = new DefaultDrawerMenuFactory(
				GeoGebraConstants.Platform.WEB,
				GeoGebraConstants.Version.GRAPHING,
				null,
				null,
				false,
				false);
		DrawerMenu menu = factory.createDrawerMenu(getApp());

		for (MenuItemGroup menuItemGroup : menu.getMenuItemGroups()) {
			List<MenuItem> menuItems = menuItemGroup.getMenuItems();
			assertThat(
					menuItems,
					not(CoreMatchers.<MenuItem>hasItem(
							hasProperty("action", is(in(fileFeatureEnabledActions))))));
		}
	}

	/**
	 * Apps without file features (e.g. the native Bayern Grafikrechner apps) must not offer anything
	 * related to GeoGebra materials or accounts in the drawer menu, even if a user is logged in.
	 */
	@Test
	void testNoFileOrAccountItemsWhenFileFeaturesDisabled() {
		setupApp(SuiteSubApp.GRAPHING);
		// logged in, so that the user group would show the profile and sign out items
		Mockito.when(logInOperation.isLoggedIn()).thenReturn(true);
		// open (search view), save (online), share, and the sign in/user group items
		Action[] fileFeatureEnabledActions = {
			Action.SHOW_SEARCH_VIEW,
			Action.SAVE_FILE,
			Action.SHARE_FILE,
			Action.SIGN_IN,
			Action.SIGN_OUT,
			Action.OPEN_PROFILE_PAGE
		};
		DrawerMenuFactory factory = new DefaultDrawerMenuFactory(
				GeoGebraConstants.Platform.ANDROID,
				GeoGebraConstants.Version.SUITE,
				null, // version number
				logInOperation,
				true, // createExamEntry
				false, // enableFileFeatures
				false, // isSuiteApp (no app switcher)
				true); // createSwitchCalcEntry
		DrawerMenu menu = factory.createDrawerMenu(getApp());

		// only the main group (clear, export, exam) and the secondary group (settings, help),
		// the user group (sign in, or profile and sign out) is omitted
		assertEquals(2, menu.getMenuItemGroups().size());
		// none of the remaining items is a file or account feature
		for (MenuItemGroup menuItemGroup : menu.getMenuItemGroups()) {
			List<MenuItem> menuItems = menuItemGroup.getMenuItems();
			assertThat(
					menuItems,
					not(CoreMatchers.<MenuItem>hasItem(
							hasProperty("action", is(in(fileFeatureEnabledActions))))));
		}
	}

	@Test
	void testSwitchCalculator() {
		setupApp(SuiteSubApp.GRAPHING);
		DrawerMenuFactory factory = new DefaultDrawerMenuFactory(
				GeoGebraConstants.Platform.IOS,
				GeoGebraConstants.Version.SUITE,
				null,
				null,
				false,
				false,
				true,
				true);
		DrawerMenu menu = factory.createDrawerMenu(getApp());
		MenuItemGroup group = menu.getMenuItemGroups().get(1);

		// Contains Switch calculator above the settings item
		assertThat(
				group.getMenuItems(),
				containsInRelativeOrder(
						hasProperty("action", is(Action.SWITCH_CALCULATOR)),
						hasProperty("action", is(Action.SHOW_SETTINGS))));
	}

	@Test
	void testCalculatorHasHelpAndFeedback() {
		setupApp(SuiteSubApp.GRAPHING);
		DrawerMenuFactory factory = new DefaultDrawerMenuFactory(
				GeoGebraConstants.Platform.WEB,
				GeoGebraConstants.Version.SUITE,
				null,
				null,
				false,
				false,
				true,
				true);
		DrawerMenu menu = factory.createDrawerMenu(getApp());
		MenuItem item = menu.getMenuItemGroups().get(1).getMenuItems().get(2);

		assertEquals(Icon.HELP, item.getIcon());
		assertEquals("HelpAndFeedback", item.getLabel());
	}

	@Test
	void testPartnerHasNoHelpAndFeedback() {
		setupApp(SuiteSubApp.GRAPHING);
		Action[] helpAndFeedbackActions = {
			Action.SHOW_TUTORIALS, Action.SHOW_FORUM, Action.REPORT_PROBLEM, Action.SHOW_LICENSE
		};
		DrawerMenuFactory factory = new ExternalDrawerMenuFactory(
				GeoGebraConstants.Platform.WEB,
				GeoGebraConstants.Version.SUITE,
				null,
				null,
				false,
				false,
				true,
				true);
		DrawerMenu menu = factory.createDrawerMenu(getApp());

		for (MenuItemGroup menuItemGroup : menu.getMenuItemGroups()) {
			List<MenuItem> menuItems = menuItemGroup.getMenuItems();
			assertThat(
					menuItems,
					not(CoreMatchers.hasItem(hasProperty("action", is(in(helpAndFeedbackActions))))));
		}
	}
}
