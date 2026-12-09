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

import static org.geogebra.test.TestStringUtil.unicode;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.geogebra.common.AppCommonFactory;
import org.geogebra.common.awt.GColor;
import org.geogebra.common.euclidian.EuclidianController;
import org.geogebra.common.euclidian.EuclidianView;
import org.geogebra.common.euclidian.draw.DrawLocus;
import org.geogebra.common.jre.headless.AppCommon;
import org.geogebra.common.jre.headless.GgbAPIHeadless;
import org.geogebra.common.jre.plugin.ScriptManagerJre;
import org.geogebra.common.kernel.CommandLookupStrategy;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.Path;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoInputBox;
import org.geogebra.common.kernel.kernelND.GeoPointND;
import org.geogebra.common.main.settings.EuclidianSettings;
import org.geogebra.common.move.ggtapi.models.json.JSONException;
import org.geogebra.common.move.ggtapi.models.json.JSONObject;
import org.geogebra.common.move.ggtapi.models.json.JSONTokener;
import org.geogebra.common.plugin.Event;
import org.geogebra.common.plugin.EventType;
import org.geogebra.common.plugin.GgbAPI;
import org.geogebra.common.plugin.JsObjectWrapper;
import org.geogebra.common.plugin.LineAwareErrorCollector;
import org.geogebra.common.plugin.ScriptManager;
import org.geogebra.common.util.StringUtil;
import org.geogebra.common.util.debug.Log;
import org.geogebra.editor.share.util.Greek;
import org.geogebra.editor.share.util.Unicode;
import org.geogebra.test.EventAccumulator;
import org.geogebra.test.TestEvent;
import org.geogebra.test.annotation.Issue;
import org.geogebra.test.commands.ErrorAccumulator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class GgbApiTest {
	private AppCommon app;
	private GgbAPI api;

	/**
	 * Initialize app.
	 */
	@BeforeEach
	void setupApp() {
		app = AppCommonFactory.create3D();
		api = new GgbAPIHeadless(app) {

			@Override
			public void setAlgebraOptions(Object options) {
				//
			}

			@Override
			protected JsObjectWrapper getWrapper(Object options) {
				return new JsObjectWrapperCommon(options);
			}
		};
	}

	@Test
	void testCaption() {
		api.evalCommand("b=1");
		api.evalCommand("SetCaption[b,\"%n rocks\"]");
		assertThat(api.getCaption("b", false), is("%n rocks"));
		assertThat(api.getCaption("b", true), is("b rocks"));
	}

	@Test
	void evalCommandShouldFireAddEventOncePerCall() {
		EventAccumulator eventAccumulator = new EventAccumulator();
		app.getEventDispatcher().addEventListener(eventAccumulator);
		api.evalCommand("a: r=cos(3" + Unicode.theta + ")");
		api.evalCommand("a: r=cos(2" + Unicode.theta + ")");
		assertEquals(Arrays.asList("ADD a", "REMOVE a", "ADD a"), eventAccumulator.getEvents());
	}

	@Test
	void evalCommandGetLabelsShouldReturnExplicitLabel() {
		assertEquals("A", api.evalCommandGetLabels("A=(1,2)"));
	}

	@Test
	void evalCommandGetLabelsShouldReturnAutomaticLabel() {
		assertEquals("A", api.evalCommandGetLabels("(1,2)"));
		assertEquals("B", api.evalCommandGetLabels("(3,4)"));
	}

	@Test
	void evalCommandGetLabelsShouldReturnAllOutputs() {
		assertEquals("A,B", api.evalCommandGetLabels("Intersect(x^2+y^2=4,y=0)"));
	}

	@Test
	void evalCommandGetLabelsShouldHandleMultipleLines() {
		assertEquals("a,b", api.evalCommandGetLabels("a=1\nb=2"));
		assertEquals("c", api.evalCommandGetLabels("c=3\n\n"));
	}

	@Test
	void evalCommandGetLabelsShouldReturnNullForNoOutput() {
		api.evalCommand("a=1");
		assertNull(api.evalCommandGetLabels("SetValue(a,2)"));
		assertEquals(2, app.getKernel().lookupLabel("a").evaluateDouble(), 0);
	}

	@Test
	void evalCommandGetLabelsShouldReturnNullForInvalidInput() {
		assertNull(api.evalCommandGetLabels("Circle(1,2,3,4,5)"));
		assertNull(api.evalCommandGetLabels("1+"));
		assertArrayEquals(new String[0], api.getAllObjectNames());
	}

	@Test
	void evalCommandGetLabelListShouldReturnLabels() {
		ErrorAccumulator errors = new ErrorAccumulator();
		assertEquals(
				List.of("A", "B"), api.evalCommandGetLabelList("Intersect(x^2+y^2=4,y=0)", errors));
		assertEquals(List.of("a", "b"), api.evalCommandGetLabelList("a=1\nb=2", errors));
		assertEquals("", errors.getErrors());
	}

	@Test
	void evalCommandGetLabelListShouldReturnEmptyListForNoOutput() {
		ErrorAccumulator errors = new ErrorAccumulator();
		api.evalCommand("a=1");
		assertEquals(List.of(), api.evalCommandGetLabelList("SetValue(a,2)", errors));
		assertEquals("", errors.getErrors());
	}

	@Test
	void evalCommandGetLabelListShouldReportSyntaxError() {
		ErrorAccumulator errors = new ErrorAccumulator();
		assertEquals(List.of(), api.evalCommandGetLabelList("1+", errors));
		assertEquals("Please check your input", errors.getErrors());
		assertArrayEquals(new String[0], api.getAllObjectNames());
	}

	@Test
	void evalCommandGetLabelListShouldReportCommandErrorWithoutSyntax() {
		LineAwareErrorCollector errors = new LineAwareErrorCollector();
		assertEquals(List.of(), api.evalCommandGetLabelList("Circle(1,2,3,4,5)", errors));
		assertThat(errors.getAllErrors(), startsWith("Command Circle: Illegal number of arguments: 5"));
		assertArrayEquals(new String[0], api.getAllObjectNames());
	}

	@Test
	void evalCommandGetLabelListShouldIncludeLineNumberInError() {
		LineAwareErrorCollector errors = new LineAwareErrorCollector();
		assertEquals(List.of("a"), api.evalCommandGetLabelList("1+1\nCircle(1,2,3,4,5)", errors));
		assertEquals("Line 2: Command Circle: Illegal number of arguments: 5", errors.getAllErrors());
		assertArrayEquals(new String[] {"a"}, api.getAllObjectNames());
	}

	@Test
	void evalCommandGetLabelListShouldContinueAfterInvalidLine() {
		LineAwareErrorCollector errors = new LineAwareErrorCollector();
		assertEquals(List.of("a", "b"), api.evalCommandGetLabelList("a=1\n1+\nb=2", errors));
		assertEquals("Line 2: Please check your input", errors.getAllErrors());
		assertArrayEquals(new String[] {"a", "b"}, api.getAllObjectNames());
	}

	@Test
	void evalCommandGetLabelListShouldRestoreCommandLookupStrategy() {
		Kernel kernel = app.getKernel();
		CommandLookupStrategy strategy = kernel.getCommandLookupStrategy();
		api.evalCommandGetLabelList("a=1", new ErrorAccumulator());
		assertEquals(strategy, kernel.getCommandLookupStrategy());
		api.evalCommandGetLabelList("1+", new ErrorAccumulator());
		assertEquals(strategy, kernel.getCommandLookupStrategy());
	}

	@Test
	@Issue("APPS-7149")
	void evalCommandShouldAcceptRenamedCommand() {
		api.evalCommand("DelaunayTriangulation(e^(i*{1,2,3,4,5,6}))");
		assertArrayEquals(new String[] {"graph1"}, api.getAllObjectNames());
	}

	@Test
	@Issue("APPS-7195")
	void doubleFormattingTest() {
		api.evalCommand("a=1.0");
		assertThat(api.getXML("a"), containsString("<value val=\"1\"/>"));
	}

	@Test
	void testEvalMathML() {
		api.evalMathML(
				"<mrow><mi> x</mi><mo> +</mo><mrow><mi> 1</mi><mo>/</mo><mi> 2</mi></mrow></mrow>");
		assertThat(api.getLaTeXString("f"), is("x + \\frac{1}{2}"));
		assertThat(api.getValueString("f", true), is("f(x) = x + 1 / 2"));
	}

	@Test
	void testEvalLaTeX() {
		api.evalLaTeX("latex(x)=\\sqrt{x}", 0);
		assertThat(api.getLaTeXString("latex"), is("\\sqrt{x}"));
		assertThat(api.getValueString("latex", true), is("latex(x) = sqrt(x)"));
	}

	@Test
	void testEvalLaTeXBinom() {
		api.evalLaTeX("b=\\binom{10}{2}", 0);
		assertThat(api.getLaTeXString("b"), is("45"));
	}

	@Test
	void testEvalLaTeXLog() {
		api.evalLaTeX("l=\\log_5(25)", 0);
		assertThat(api.getLaTeXString("l"), is("2"));
	}

	@Test
	void testEvalLaTeXGreek() {
		List<String> set = Arrays.asList(
				"Alpha", "Beta", "Epsilon", "Zeta", "Eta", "Iota", "Kappa", "Mu", "Nu", "Omicron", "Rho",
				"Tau", "Chi", "phi", "epsilon");
		for (Greek letter : Greek.values()) {
			if (!set.contains(letter.name())) {
				assertLaTeXGreekEval(letter.name(), String.valueOf(letter.unicode));
			}
		}
		assertLaTeXGreekEval("varphi", "\u03C6");
		assertLaTeXGreekEval("varpi", "\u03D6");
		assertLaTeXGreekEval("vartheta", "\u03D1");
		assertLaTeXGreekEval("varepsilon", "\u03B5");
		assertLaTeXGreekEval("varrho", "\u03F1");
		assertLaTeXGreekEval("phi", "\u03D5");
		assertLaTeXGreekEval("epsilon", "\u03F5");
	}

	private void assertLaTeXGreekEval(String latex, String unicode) {
		api.newConstruction();
		api.evalLaTeX("x\\" + latex + "=42", 0);
		assertEquals("42", api.getLaTeXString("x" + unicode), latex + " not parsed as " + unicode);
	}

	@Test
	void testOldPolylineSyntaxRedirectoToPenstroke() {
		app.setGraphingConfig();
		// eval xml will mark the object as needing update
		api.evalXML("<expression label=\"stroke1\" "
				+ "exp=\"PolyLine[(-3.5800,2.7200), (NaN,NaN), true]\" />"
				+ "<element type=\"penstroke\" label=\"stroke1\">"
				+ "<show object=\"true\" label=\"false\" ev=\"8\"/>"
				+ "<lineStyle thickness=\"144\" type=\"0\" typeHidden=\"1\"/>"
				+ "</element>");

		// will actually update the geo
		app.getActiveEuclidianView().repaintView();

		// check if the stroke width matches (line width is half of line thickness, a delta of 0
		// is intentional, no rounding errors should happen)
		GeoElement stroke = lookup("stroke1");
		DrawLocus strokeDrawable = (DrawLocus) app.getActiveEuclidianView().getDrawableFor(stroke);
		assertEquals(72, strokeDrawable.getDecoStroke().getLineWidth(), 0);
	}

	@Test
	void testLabelStyle() {
		api.evalCommand("a=7");
		api.setLabelStyle("a", 1);
		assertEquals(1, api.getLabelStyle("a"));
		api.setLabelStyle("a", 0);
		assertEquals(0, api.getLabelStyle("a"));
		api.setLabelStyle("a", 100);
		assertEquals(0, api.getLabelStyle("a"));
	}

	@Test
	void testRenameObject() {
		api.evalCommand("a=1");

		assertFalse(api.renameObject("a", "$"));
		assertFalse(api.renameObject("a", "$$"));
		assertFalse(api.renameObject("a", "$1"));
		assertFalse(api.renameObject("a", "$$1"));
		assertFalse(api.renameObject("a", "$b"));
		assertFalse(api.renameObject("a", "$b=2"));
		assertFalse(api.renameObject("a", "b=2"));
		assertFalse(api.renameObject("a", "1"));
		assertFalse(api.renameObject("a", "1b"));

		assertTrue(api.renameObject("a", "b"));
		assertTrue(api.renameObject("b", Unicode.Alpha + ""));
	}

	@Test
	void testGrid() {
		api.setGridVisible(false);
		assertFalse(api.getGridVisible());
		assertFalse(api.getGridVisible(1));
		api.setGridVisible(true);
		assertTrue(api.getGridVisible());
		assertTrue(api.getGridVisible(1));
	}

	@Test
	void testAxes() {
		api.evalCommand("SetVisibleInView[xAxis,1,true]");
		api.evalCommand("SetVisibleInView[yAxis,1,true]");
		assertTrue(api.getVisible("xAxis", 1));
		assertTrue(api.getVisible("yAxis", 1));

		api.evalCommand("SetVisibleInView[xAxis,1,false]");
		api.evalCommand("SetVisibleInView[yAxis,1,false]");
		assertFalse(api.getVisible("xAxis", 1));
		assertFalse(api.getVisible("yAxis", 1));
	}

	@Test
	void perspectiveTest() {
		api.setPerspective("G");
		assertFalse(app.showView(App.VIEW_ALGEBRA));
		String geometryXML = api.getPerspectiveXML();
		api.setPerspective("AG");
		assertTrue(app.showView(App.VIEW_ALGEBRA));
		api.setPerspective(geometryXML);
		assertFalse(app.showView(App.VIEW_ALGEBRA));
		assertTrue(app.showView(App.VIEW_EUCLIDIAN));
	}

	@Test
	void viewChanged2DTest() {
		ScriptManager scriptManager = prepareScriptManager();

		EuclidianView euclidianView = app.getActiveEuclidianView();
		euclidianView.setCoordSystem(30, 40, 5, 6);

		ArgumentCaptor<Event> eventCaptor = ArgumentCaptor.forClass(Event.class);

		Mockito.verify(scriptManager, times(1)).sendEvent(eventCaptor.capture());

		List<Event> capturedEvents = eventCaptor.getAllValues();
		assertEquals(1, capturedEvents.size());

		Event event = capturedEvents.get(0);
		assertEquals(EventType.VIEW_CHANGED_2D, event.type);

		Map<String, Object> jsonArgument = event.jsonArgument;
		assertEquals(30d, jsonArgument.get("xZero"));
		assertEquals(40d, jsonArgument.get("yZero"));
		assertEquals(5d, jsonArgument.get("scale"));
		assertEquals(6d, jsonArgument.get("yscale"));
	}

	@Test
	void setCoordsTest2D() {
		api.evalCommand("A=(1,2)");
		api.setCoords("A", 3, 4);
		assertEquals("A = (3, 4)", api.getValueString("A"));
	}

	@Test
	void setCoordsTest3D() {
		api.evalCommand("A=(1,2,3)");
		api.setCoords("A", 3, 4, 5);
		assertEquals("A = (3, 4, 5)", api.getValueString("A"));

		api.evalCommand("stroke=PenStroke()");
		api.setCoords("stroke", 1, 2, 3, 4, Double.NaN, Double.NaN, 5, 6, 7, 8);
		assertEquals(
				"PenStrokeBezier[1.0000E0,2.0000E0,1,3.0000E0,4.0000E0,0,NaN,NaN,"
						+ "0,5.0000E0,6.0000E0,1,7.0000E0,8.0000E0,0,NaN,NaN,0]",
				api.getCommandString("stroke"));
	}

	@Test
	void objectListenerShouldSurviveRedefine() {
		MockScriptManager scriptManager = prepareScriptManager();

		api.evalCommand("C=1");
		api.evalCommand("ans = ?");
		api.evalCommand("input = InputBox(ans)");
		api.evalCommand("correct = ans == 2*C");
		GeoInputBox input = (GeoInputBox) lookup("input");
		scriptManager.registerObjectUpdateListener("correct", "onUpdate");

		input.updateLinkedGeo("2");
		Mockito.verify(scriptManager, times(1)).evalJavaScript("onUpdate(\"correct\");");

		input.updateLinkedGeo("2 + C");
		Mockito.verify(scriptManager, times(2)).evalJavaScript("onUpdate(\"correct\");");
	}

	@Test
	void updateScriptShouldBeCalledOnce() {
		api.evalCommand("C=1");
		api.evalCommand("ans = ?");
		api.evalCommand("input = InputBox(ans)");
		api.evalCommand("correct = ans == 2*C");
		GeoInputBox input = (GeoInputBox) lookup("input");
		app.getScriptManager().registerObjectUpdateListener("correct", "onUpdate");
		EventAccumulator listener = new EventAccumulator();
		app.getEventDispatcher().addEventListener(listener);

		input.updateLinkedGeo("2");
		assertEquals(
				Arrays.asList("UPDATE ans", "UPDATE input", "UPDATE correct", "REDEFINE ans"),
				listener.getEvents());
		listener.getEvents().clear();
		input.updateLinkedGeo("2 + C");
		assertEquals(
				Arrays.asList("UPDATE ans", "UPDATE input", "UPDATE correct", "REDEFINE ans"),
				listener.getEvents());
	}

	private GeoElement lookup(String input) {
		return app.getKernel().lookupLabel(input);
	}

	@Test
	void globalListenerShouldSurviveAttach() {
		MockScriptManager scriptManager = prepareScriptManager();

		api.evalCommand("A=(0,0)");
		api.evalCommand("C=(1,1)");
		api.evalCommand("Circle(C,1)");
		api.evalCommand("l: x = y");
		scriptManager.registerObjectUpdateListener("A", "onUpdate");
		scriptManager.registerUpdateListener("onUpdateGlobal");

		app.getKernel()
				.getAlgoDispatcher()
				.attach((GeoPointND) lookup("C"), (Path) lookup("l"), app.getActiveEuclidianView(), null);
		lookup("A").notifyUpdate();
		Mockito.verify(scriptManager, times(1)).evalJavaScript("onUpdate(\"A\");");
		Mockito.verify(scriptManager, times(1)).evalJavaScript("onUpdateGlobal(\"A\");");
	}

	private MockScriptManager prepareScriptManager() {
		MockScriptManager scriptManager = Mockito.spy(new MockScriptManager());
		app.getEventDispatcher().addEventListener(scriptManager);
		app.setScriptManager(scriptManager);
		return scriptManager;
	}

	@Test
	void viewClicked2DTest() {
		app.getKernel()
				.getAlgebraProcessor()
				.processAlgebraCommand("Polygon((0, 0), (20, 0), (0, -20))", false);

		ScriptManager scriptManager = prepareScriptManager();

		EuclidianController ec = app.getActiveEuclidianView().getEuclidianController();
		ec.wrapMousePressed(new TestEvent(300, 400));

		ArgumentCaptor<Event> eventCaptor = ArgumentCaptor.forClass(Event.class);

		Mockito.verify(scriptManager, times(2)).sendEvent(eventCaptor.capture());

		List<Event> capturedEvents = eventCaptor.getAllValues();
		assertEquals(2, capturedEvents.size());

		Event event = capturedEvents.get(0);
		assertEquals(EventType.MOUSE_DOWN, event.type);

		Map<String, Object> jsonArgument = event.jsonArgument;
		assertEquals(1.7d, jsonArgument.get("x"));
		assertEquals(-1.7d, jsonArgument.get("y"));

		String[] hits = (String[]) jsonArgument.get("hits");

		assertEquals(1, hits.length);
		assertEquals("t1", hits[0]);
	}

	@Test
	void dragEnd2DTest() {
		app.getKernel()
				.getAlgebraProcessor()
				.processAlgebraCommand("Polygon((0, 0), (20, 0), (0, -20))", false);

		ScriptManager scriptManager = prepareScriptManager();

		EuclidianController ec = app.getActiveEuclidianView().getEuclidianController();

		ec.setDraggingDelay(0);
		ec.wrapMousePressed(new TestEvent(300, 400));
		ec.wrapMouseDragged(new TestEvent(302, 402), true);
		ec.wrapMouseReleased(new TestEvent(302, 402));

		ArgumentCaptor<Event> eventCaptor = ArgumentCaptor.forClass(Event.class);

		Mockito.verify(scriptManager, Mockito.atLeast(1)).sendEvent(eventCaptor.capture());

		List<Event> capturedEvents = eventCaptor.getAllValues();

		int dragEndEvents = 0;
		for (Event event : capturedEvents) {
			if (event.type == EventType.DRAG_END) {
				assertEquals("t1", event.argument);
				dragEndEvents++;
			}
		}

		assertEquals(1, dragEndEvents);
	}

	@Test
	void testGetValueString() {
		app.getLocalization().setLocale(Locale.FRANCE);
		api.evalCommand("f(x) = If(x > 3, x, 3)");
		assertThat(api.getValueString("f", true), is("f(x) = Si(x > 3, x, 3)"));
		assertThat(api.getValueString("f", false), is("f(x) = If[x > 3, x, 3]"));
	}

	@Test
	void notLocalizedValueStringShouldHaveHighPrecision() {
		api.evalCommand("A=(1/3,1/3)");
		api.evalCommand("c=Circle(O,(2,2))");
		assertThat(api.getValueString("A", false), is("A = (0.3333333333333, 0.3333333333333)"));
		assertThat(api.getValueString("A", true), is("A = (0.33, 0.33)"));
		assertThat(api.getValueString("c", false), is(unicode("c: x^2 + y^2 = 8")));
	}

	@Test
	void testSetGraphicsOptions() throws JSONException {
		String json = "{gridColor:\"#FF0000\", bgColor: \"#0000ff\", "
				+ " gridDistance: {\"x\": 1.5, \"y\":0.5, \"theta\":0.1234}"
				+ "}";

		JSONObject jso = new JSONObject(new JSONTokener(json));
		api.setGraphicsOptions(1, jso);
		assertEquals(app.getActiveEuclidianView().getGridColor(), GColor.RED);
		assertEquals(app.getActiveEuclidianView().getBackgroundCommon(), GColor.BLUE);
	}

	@Test
	void testDistanceOptions() throws JSONException {
		String json = "{gridDistance: {\"x\": 1.5, \"y\":0.5}" + "}";

		JSONObject jso = new JSONObject(new JSONTokener(json));
		api.setGraphicsOptions(1, jso);
		assertArrayEquals(
				new double[] {1.5, 0.5, Math.PI / 6}, app.getActiveEuclidianView().getGridDistances(), 0);
	}

	@Test
	void testDistanceOptionsWithTheta() throws JSONException {
		String json = "{gridDistance: {\"x\": 1.5, \"y\":0.5, \"theta\":0.1234}" + "}";

		JSONObject jso = new JSONObject(new JSONTokener(json));
		api.setGraphicsOptions(1, jso);
		assertArrayEquals(
				new double[] {1.5, 0.5, 0.1234}, app.getActiveEuclidianView().getGridDistances(), 0);
	}

	@Test
	void testAutomaticDistanceOptions() throws JSONException {
		String json = "{gridDistance: {}}";
		JSONObject jso = new JSONObject(new JSONTokener(json));
		api.setGraphicsOptions(1, jso);
		assertTrue(app.getSettings().getEuclidian(1).getAutomaticGridDistance());
	}

	@Test
	void testDistanceOptionsWithNegativeValues() throws JSONException {
		EuclidianSettings es = app.getSettings().getEuclidian(1);
		double[] distances = {1.5, 0.5, 0};
		es.setGridDistances(distances);
		String json = "{gridDistance: {\"x\": -1.0, \"y\":-1.0}}";
		JSONObject jso = new JSONObject(new JSONTokener(json));
		api.setGraphicsOptions(1, jso);
		assertArrayEquals(distances, es.getGridDistances(), 0);
	}

	@Test
	void testHasUnlabeledPredecessors() {
		api.evalCommand("a=Segment((0,0),(1,0))");
		api.evalCommand("b=2*a");
		assertTrue(api.hasUnlabeledPredecessors("a"));
		assertFalse(api.hasUnlabeledPredecessors("b"));
	}

	@Test
	void setFixedShouldNotTriggerSelection() {
		api.evalCommand("a=42");
		EventAccumulator acc = new EventAccumulator();
		app.getEventDispatcher().addEventListener(acc);
		api.setFixed("a", false, false);
		assertEquals(List.of("UPDATE_STYLE a"), acc.getEvents());
	}

	private final class MockScriptManager extends ScriptManagerJre {
		MockScriptManager() {
			super(GgbApiTest.this.app);
		}

		@Override
		protected Object toNativeArray(ArrayList<String> args) {
			return args.toArray(new Object[0]);
		}

		@Override
		protected void callListener(String fn, Object[] args) {
			evalJavaScript(fn + "(\"" + StringUtil.join("\",\"", args) + "\");");
		}

		@Override
		protected void evalJavaScript(String jsFunction) {
			// stub
		}
	}

	private static class JsObjectWrapperCommon extends JsObjectWrapper {
		private final Object nativeObject;

		JsObjectWrapperCommon(Object nativeObject) {
			this.nativeObject = nativeObject;
		}

		@Override
		protected Object getValue(String key) {
			return ((JSONObject) nativeObject).opt(key);
		}

		@Override
		protected JsObjectWrapper wrap(Object nativeObject) {
			return new JsObjectWrapperCommon(nativeObject);
		}

		@Override
		public void setProperty(String property, Object value) {
			try {
				((JSONObject) nativeObject).put(property, value);
			} catch (JSONException e) {
				Log.debug(e);
			}
		}

		@Override
		public void setProperty(String property, int value) {
			try {
				((JSONObject) nativeObject).put(property, value);
			} catch (JSONException e) {
				Log.debug(e);
			}
		}

		@Override
		public Object getNativeObject() {
			return nativeObject;
		}
	}
}
