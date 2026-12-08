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

package org.geogebra.common.kernel.commands;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.geogebra.common.AppCommonFactory;
import org.geogebra.common.BaseUnitTest;
import org.geogebra.common.gui.view.algebra.EvalInfoFactory;
import org.geogebra.common.jre.headless.AppCommon;
import org.geogebra.common.kernel.CircularDefinitionException;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoFunction;
import org.geogebra.common.kernel.geos.GeoLocusStroke;
import org.geogebra.common.kernel.geos.GeoNumeric;
import org.geogebra.common.kernel.geos.GeoPoint;
import org.geogebra.common.kernel.geos.GeoPolygon;
import org.geogebra.common.kernel.geos.GeoSegment;
import org.geogebra.common.kernel.geos.GeoText;
import org.geogebra.common.kernel.geos.SegmentStyle;
import org.geogebra.common.kernel.kernelND.GeoElementND;
import org.geogebra.common.kernel.kernelND.GeoSurfaceCartesian2D;
import org.geogebra.common.main.App;
import org.geogebra.common.main.error.ErrorHandler;
import org.geogebra.common.plugin.GeoClass;
import org.geogebra.common.util.AsyncOperation;
import org.geogebra.common.util.IndexHTMLBuilder;
import org.geogebra.editor.share.util.Unicode;
import org.geogebra.test.EventAccumulator;
import org.geogebra.test.TestErrorHandler;
import org.geogebra.test.TestStringUtil;
import org.geogebra.test.annotation.Issue;
import org.geogebra.test.commands.AlgebraTestHelper;
import org.geogebra.test.commands.ErrorAccumulator;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.TypeSafeMatcher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RedefineTest extends BaseUnitTest {

	private AlgebraProcessor ap;
	private App app;

	/**
	 * Initialize app & algebra processor.
	 */
	@BeforeEach
	void setAppAndAlgebraProcessor() {
		ap = getApp().getKernel().getAlgebraProcessor();
		app = getApp();
		getKernel().setLoadingMode(false);
	}

	@Override
	public AppCommon createAppCommon() {
		return AppCommonFactory.create3D();
	}

	private void t(String input, String expected) {
		AlgebraTestHelper.checkSyntaxSingle(
				input, new String[] {expected}, ap, StringTemplate.xmlTemplate);
	}

	private void tRound(String input, String expected) {
		AlgebraTestHelper.checkSyntaxSingle(
				input, new String[] {expected}, ap, StringTemplate.editTemplate);
	}

	private void checkError(String s, String msg) {
		ErrorAccumulator errorStore = new ErrorAccumulator();
		app.getKernel()
				.getAlgebraProcessor()
				.processAlgebraCommandNoExceptionHandling(s, false, errorStore, false, null);
		assertEquals(msg, errorStore.getErrors());
	}

	@Test
	void breakingTypeChangeShouldRaiseException() {
		t("A=(1,1)", "(1, 1)");
		t("B=(1,0)", "(1, 0)");
		t("C=(0,0)", "(0, 0)");
		t("D=(0,1)", "(0, 1)");
		t("poly1=Polygon[A,B,C,D]", "1", "1", "1", "1", "1");
		t("a", "1"); // polygon side
		app.getKernel().setUndoActive(true);
		app.getKernel().initUndoInfo();
		app.storeUndoInfo();
		checkError("A(x)=x", "Redefinition failed");
		checkError("A(x)=(", "Unbalanced brackets \nA(x)=( ");
		checkError("A(x)=1+", "Please check your input");
		t("A", "(1, 1)");
		t("poly1", "1");
		t("a", "1");
	}

	@Test
	void testErrors() {
		t("f(x)=x", "x");
		checkError("f(x)=f(x)+x", "Circular definition");
		checkError("f(x)=y", "Invalid function:\n" + "Please enter an explicit function in x");
		checkError("f(t)=y", "Invalid function:\n" + "Please enter an explicit function in t");
		checkError("f(t)=x", "Invalid function:\n" + "Please enter an explicit function in t");
		checkError("f(x)=3/(x^2+y^2=1)", "Illegal division \n" + "3 /  x\u00B2 + y\u00B2 = 1 ");
		checkError("f(x)=3*(x^2+y^2=1)", "Illegal multiplication \n" + "3 *  x\u00B2 + y\u00B2 = 1 ");
		checkError("f(x)=3+(x^2+y^2=1)", "Illegal addition \n" + "3 +  x\u00B2 + y\u00B2 = 1 ");
		checkError("f(x)=3-(x^2+y^2=1)", "Illegal subtraction \n" + "3 -  x\u00B2 + y\u00B2 = 1 ");
		checkError("f(x)=3^(x^2+y^2=1)", "Illegal exponent \n" + "3 ^  x\u00B2 + y\u00B2 = 1 ");
		checkError("f(x)=sin(x^2+y^2=1)", "Illegal argument \n" + "sin(  x\u00B2 + y\u00B2 = 1 ) ");
		checkError("f(x)=sin(1,2,3)", "Please check your input");
		checkError("{1,2,3}\\(1,2)", "Illegal list operation \n" + "{1, 2, 3} \\ (1, 2) ");
	}

	@Test
	void testErrorUndefined() {
		checkError("Rename(f,\"fff\")", "Please check your input :\n" + "Undefined variable \n" + "f ");
	}

	@Test
	void curlyBracketsShouldNotAffectRedefine() {
		t("r=1", "1");
		t("r_2=2*r", "2");
		t("r_3=3*r_2", "6");
		t("r_{2}=3*r", "3");

		t("a=7", "7");
		t("A=(1,1)", "(1, 1)");
		t("B=(1,0)", "(1, 0)");
		t("C=(0,0)", "(0, 0)");
		t("D=(0,1)", "(0, 1)");
		t("poly1=Polygon[A,B,C,D]", "1", "1", "1", "1", "1");
		assertEquals("a_1 = Segment(A, B, poly1)", lookup("a_1").getDefinitionForInputBar());
		t("a_{1} = Segment(A, B, poly1)");
		ap.changeGeoElement(
				lookup("a_1"), "a_{1} = Segment(A, B, poly1)", true, true, TestErrorHandler.INSTANCE, null);
	}

	@Test
	void undoShouldNotRandomize() {
		app.setRandomSeed(42);
		activateUndo();
		t("a=random()", "0.7275636800328681");

		app.storeUndoInfo();
		t("1", "1");
		app.storeUndoInfo();
		app.getKernel().undo();

		t("a", "0.7275636800328681");
	}

	@Test
	void randomizeUpdateConstruction() {
		app.setRandomSeed(42);
		activateUndo();
		t("b=100", "100");
		t("a=randomUniform(0,b)", "72.75636800328681");
		((GeoNumeric) lookup("b")).setValue(10);
		lookup("b").resetDefinition();
		app.getKernel().updateConstruction(false);
		t("a", "10");
	}

	@Test
	void setValueShouldChangeRandom() {
		app.setRandomSeed(42);
		t("a=random()", "0.7275636800328681");
		t("SetValue(a,0.5)");
		t("a", "0.5");
	}

	@Test
	void setValueShouldChangeRandomSequence() {
		app.setRandomSeed(42);
		add("a=Sequence(RandomBetween(1,k),k,1,5)");
		t("SetValue(a,{3,-2,3,2,5})");
		t("a", "{1, 1, 3, 2, 5}");
	}

	@Test
	void setValueShouldChangeShuffle() {
		app.setRandomSeed(42);
		t("L_1=Shuffle(1..10)", "{8, 7, 3, 2, 6, 10, 4, 1, 5, 9}");
		t("SetValue(L_1, {1, 2, 3, 4, 5, 6, 7, 11, 9, 10})");
		t("L_1", "{1, 2, 3, 4, 5, 6, 7, 9, 10, 8}");
	}

	@Test
	void undoShouldNotRandomizeShuffle() {
		app.setRandomSeed(42);
		activateUndo();
		t("L_1=Shuffle(1..10)", "{8, 7, 3, 2, 6, 10, 4, 1, 5, 9}");

		app.storeUndoInfo();
		t("1", "1");
		app.storeUndoInfo();
		app.getKernel().undo();

		t("L_1", "{8, 7, 3, 2, 6, 10, 4, 1, 5, 9}");
	}

	@Test
	void setValueShouldChangeRandomElement() {
		app.setRandomSeed(42);
		t("P=RandomElement((1..10,1..10))", "(8, 8)");
		t("SetValue(P, (7, 7))");
		t("P", "(7, 7)");
	}

	@Test
	void cmdRename() {
		checkError(
				"Rename[ 6*7, \"$7\" ]",
				"Command Rename:\nIllegal argument: Text \"$7\"\n\n"
						+ "Syntax:\nRename( <Object>, <Name> )");
	}

	@Test
	void functionLHSShouldRemainConic() {
		t("f(x,y)=xx+y", "x^(2) + y");
		t("a:f(x,y)=0", "(x^(2) + y) = 0");
		assertThat(lookup("a"), isConic());
		reload();
		assertThat(lookup("a"), isConic());
	}

	private Matcher<GeoElement> isConic() {
		return hasProperty("type", GeoElement::getGeoClassType, GeoClass.CONIC);
	}

	@Test
	void rigidPolygonShouldSurviveReload() {
		add("A=(1,1)");
		add("B=(1,2)");
		add("C=(2,1)");
		add("t1=Polygon(A,B,C)");
		add("t2=RigidPolygon(t1)");
		reload();
		assertEquals("t2 = Polygon(D, E, F)", lookup("t2").getDefinitionForInputBar());
	}

	@Test
	void copyOfConicShouldNotBeCellRange() {
		t("B20:x^2+y=0", "x^(2) + y = 0");
		t("D20=B20", "x^(2) + y = 0");
		assertThat(lookup("D20"), isConic());
		reload();
		assertThat(lookup("D20"), isConic());
	}

	@Test
	void pointOnSplineShouldMove() {
		t("A=(1, 1)", "(1, 1)");
		tRound(
				"b:Spline({(0, 1),A,(1, 0)})",
				TestStringUtil.unicode("(If(t < 0.5, -2t^3 + 2.5t, 2t^3 - 6t^2 + 5.5t - 0.5),"
						+ " If(t < 0.5, -2t^3 + 0.5t + 1, 2t^3 - 6t^2 + 3.5t + 0.5))"));
		t("B:ClosestPoint(A, b)", "(1, 1)");
		t("A=(0, 0)", "(0, 0)");
		t("B", "(0, 0)");
	}

	@Test
	void pointOnFnShouldNotStayUndefined() {
		t("a=1", "1");
		t("f=axx", "(1 * x^(2))");
		t("A=Point[f]", "(0, 0)");
		t("a=?", "NaN");
		t("a=1", "1");
		t("A", "(0, 0)");
	}

	@Test
	void pointOnPartialFunctionShouldStayUndefined() {
		t("ZoomIn[0,0,100,100]");
		t("a=.9", "0.9");
		// undefined for most onscreen points
		t("f=If(x==0, 1, ?)", "If[x " + Unicode.QUESTEQ + " 0, 1, NaN]");
		t("A=Point[f, a]", "(NaN, NaN)");
		t("a=.8", "0.8");
		t("A", "(NaN, NaN)");
	}

	@Test
	void anonymousLineShouldStayLine() {
		app.getEuclidianView3D();
		app.setActiveView(App.VIEW_EUCLIDIAN3D);
		tRound("c=Circle((0,0,0),1,x=0)", "X = (0, 0, 0) + (0, - cos(t), sin(t))");
		app.setActiveView(App.VIEW_EUCLIDIAN);
		tRound("d=Circle((0,0,0),1,x=0)", "X = (0, 0, 0) + (0, - cos(t), sin(t))");

		reload();
		tRound("d", "X = (0, 0, 0) + (0, - cos(t), sin(t))");
		tRound("c", "X = (0, 0, 0) + (0, - cos(t), sin(t))");
	}

	@Test
	void updateImplicitCurve() {
		add("a=2");
		t("c:y^2 = (x^2-a^2)/x^2", "y^(2) = (x^(2) - 2^(2)) / x^(2)");
		assertFalse(lookup("c").isIndependent(), "Implicit curve with var should be dependent.");
		t("c1:y^2 = (x^2-2^2)/x^2", "y^(2) = (x^(2) - 2^(2)) / x^(2)");
		assertTrue(lookup("c1").isIndependent(), "Implicit curve without vars should be independent.");
		assertEquals(
				TestStringUtil.unicode("c: y^2 = (x^2 - 2^2) / x^2"),
				lookup("c").getAlgebraDescriptionTextOrHTMLDefault(new IndexHTMLBuilder(true)));
		t("a=3", "3");
		assertEquals(
				TestStringUtil.unicode("c: y^2 = (x^2 - 3^2) / x^2"),
				lookup("c").getAlgebraDescriptionTextOrHTMLDefault(new IndexHTMLBuilder(true)));
	}

	@Test
	void derivativeShouldNotThrowCircularException() {
		t("f(x)=x^2", "x^(2)");
		t("f'(x)=f'", "(2 * x)");
		ap.changeGeoElement(lookup("f'"), "f'(x)", true, true, TestErrorHandler.INSTANCE, obj -> {
			// no callback
		});
		t("f'(x)", "(2 * x)");
	}

	@Test
	void redefinitionShouldNotMakeUnfixed() {
		add("b:Circle(O,1)");
		add("c:xx+yy=2");
		add("d:xx+yy");
		assertFalse(lookup("b").isLocked());
		assertTrue(lookup("c").isLocked());
		assertFalse(lookup("d").isLocked());
		add("d:xx+yy=2");
		assertTrue(lookup("d").isLocked());
	}

	@Test
	void cubeShouldNotVanish() {
		add("A=O");
		add("a=1");
		add("Segment(A,a)");
		add("cb=Cube(A,B)");
		assertThat(lookup("cb"), isDefined());
		add("SetValue(a,-1)");
		assertThat(lookup("cb"), not(isDefined()));
		add("SetValue(a,1)");
		assertThat(lookup("cb"), isDefined());
	}

	@Test
	void setValueShouldKeepDefinition() {
		t("a=1", "1");
		t("A=(1, 1/a)", "(1, 1)");
		add("SetValue(a, 0)");
		t("A", "(NaN, NaN)");
		add("SetValue(a, 1)");
		t("A", "(1, 1)");
	}

	@Test
	void functionShouldStayInequality() {
		// old format: only NaN
		app.getGgbApi()
				.evalXML("<expression label=\"studans\" "
						+ "exp=\"studans: NaN\" type=\"inequality\"/>\n"
						+ "<element type=\"function\" label=\"studans\">\n"
						+ "\t<show object=\"false\" label=\"false\" ev=\"4\"/>\n"
						+ "</element>");
		assertThat(lookup("studans"), isForceInequality());
		// new format: includes function variables
		app.getGgbApi()
				.evalXML("<expression label=\"studans2\" "
						+ "exp=\"studans2(x) = ?\" type=\"inequality\"/>\n"
						+ "<element type=\"function\" label=\"studans2\">\n"
						+ "\t<show object=\"false\" label=\"false\" ev=\"4\"/>\n"
						+ "</element>");
		assertThat(lookup("studans2"), isForceInequality());
	}

	@Test
	void avRedefineShouldChangeInequalityToFunction() {
		add("f:x>3");
		add("f(x)=x+3");
		assertThat(lookup("f"), not(isForceInequality()));
	}

	@Test
	void minMaxShouldWorkForUndefinedFunctions() {
		add("a:-3<x<6");
		add("b:x<3");
		t("min=Min(a)", "-3");
		t("max=Max(a)", "6");
		t("minB=Min(b)", "-Infinity");
		t("maxB=Max(b)", "3");
		add("SetValue(a,?)");
		add("SetValue(b,?)");
		add("c=a(3)");
		add("d=b(3)");
		assertThat(lookup("d"), hasValue("false"));
		assertThat(lookup("c"), hasValue("false"));
		reload();
		assertThat(lookup("c"), hasValue("false"));
	}

	@Test
	void redefineShouldUpdateOrder() {
		add("numA:Element(1..5, 5)");
		add("numA0:2numA");
		add("numA2:1");
		add("qrow:{numA + \"\"}");
		add("numA3=numA0 - numA2");
		add("row11:{Element(qrow, 1)}");
		add("qrow:{numA3 + \"\"}");
		assertEquals("{numA3 + \"\"}", lookup("qrow").getRedefineString(false, false));
	}

	@Test
	void reloadShouldNotLabelIntersectionPaths() {
		add("a = Cube((-1, 1, 0), (1, 1, 0), Vector((0, 0, 1)))");
		add("l1 = {3x + y + z = 1, x - 3y - z = -7}");
		add("l2 = Zip(IntersectPath(P, a), P, l1)");
		reload();
		List<String> labels = getKernel().getConstruction().getGeoSetConstructionOrder().stream()
				.filter(a -> !a.isAuxiliaryObject())
				.map(GeoElement::getLabelSimple)
				.collect(Collectors.toList());
		assertEquals(Arrays.asList("a", "l1", "l2"), labels);
		assertEquals(
				"Zip(IntersectPath(P, a), P, l1)",
				lookup("l2").getDefinition(StringTemplate.defaultTemplate));
	}

	@Test
	void maskShouldStayMask() {
		GeoPolygon mask = add("q1=Polygon((0,0),(0,1),(1,1),(1,0))");
		mask.setIsMask(true);
		GeoPolygon redefined = add("q1=Polygon((0,0),(0,2),(1,2),(1,0))");
		assertTrue(redefined.isMask(), "rectangle should still be a mask");
		assertEquals(1, redefined.getAlphaValue(), 1E-5);
	}

	@Test
	void curveShouldBeDefinedAfterInputUpdate() {
		add("b=?");
		add("f(x)=?");
		GeoElement curve = add("Curve(f(t),f(t),t,-b,b)");
		add("SetValue(b,1)");
		add("SetValue(f,sin(x))");
		assertThat(curve, isDefined());
	}

	@Test
	void matrixShouldBeDefinedAfterRedefine() {
		add("m1={?}");
		add("m2=Transpose(m1)");
		add("m1={{1,2},{3,4}}");
		assertThat(lookup("m2"), hasValue("{{1, 3}, {2, 4}}"));
	}

	@Test
	void simpleRedefinitionsShouldBeSoft() {
		add("A=(1,1)");
		GeoElement m = add("m=Line(A,(1,3))");
		GeoElement redefinedM = add("m=Line(A,(1,3))");
		assertEquals(m, redefinedM); // no-op redefinition
		redefinedM = add("m=Line(A,(1,2))");
		assertEquals(m, redefinedM); // soft redefinition
		redefinedM = add("m=Line(A,Vector((1,3)))");
		assertNotEquals(m, redefinedM);
	}

	@Test
	void strokeRedefinitionsShouldBeSoft() {
		GeoElement stroke = add("stroke1=PenStroke((1,1),(2,3))");
		GeoLocusStroke redefined = add("stroke1=PenStroke((1,4),(2,5))");
		assertEquals(stroke, redefined);
		assertThat(
				redefined,
				hasValue("PenStrokeBezier[1.0000E0,4.0000E0,1,2.0000E0,5.0000E0,0," + "NaN,NaN,0]"));
	}

	@Test
	void softRedefineShouldUpdateSiblings() {
		add("c=Cone((0,0,0),(0,0,1),2)");
		EventAccumulator listener = new EventAccumulator();
		getApp().getEventDispatcher().addEventListener(listener);
		add("c=Cone((0,0,0),(0,0,1),4)");
		assertEquals(Arrays.asList("UPDATE c", "UPDATE d", "UPDATE a"), listener.getEvents());
	}

	@Test
	void pointsOnLocusShouldReload() {
		add("stroke1=PenStroke((0,0), (1,0), (2,0))");
		add("pts=Sequence(Point(stroke1, i), i, 0, 1, 0.5)");
		// only testing that it reloads OK, actual values seem a bit off
		assertThat(lookup("pts"), hasValue("{(0, 0), (1.5, 0), (?, ?)}"));
		reload();
		assertThat(lookup("pts"), hasValue("{(0, 0), (1.5, 0), (?, ?)}"));
	}

	@Test
	void selectionAllowedShouldStay() {
		GeoPoint pt = add("A=(1,2)");
		pt.setSelectionAllowed(false);
		GeoElement redefined = add("A:x=y");
		assertEquals("A", redefined.getLabelSimple());
		assertFalse(redefined.isSelectionAllowed(null), "Selection should stay disabled");
		GeoElement transformed = add("Rotate(A,90deg)");
		assertTrue(transformed.isSelectionAllowed(null), "Selection should not be copied");
	}

	@Test
	void eigenvectorsNotChangedOnReload() {
		add("c:x^2+y^2=1");
		add("c':Reflect(c, x+2y=5)");
		GeoElement p = add("P=Point(c')");
		assertThat(p, hasValue("(1.55, 3.11)"));
		reload();
		p = lookup("P");
		assertThat(p, hasValue("(1.55, 3.11)"));
	}

	@Test
	void sumShouldWorkAfterReload() {
		add("n=1");
		add("texts=First({\"foo\"}, n)");
		GeoText sum = add("sum=Sum(texts)");
		assertThat(sum, hasValue("foo"));
		add("SetValue(n,0)");
		reload();
		assertThat(lookup("sum"), hasValue(""));
		add("SetValue(n,1)");
		assertThat(lookup("sum"), hasValue("foo"));
	}

	@Test
	void speedAndStepShouldBeReplacedOnRedefine() {
		GeoNumeric slider = add("slider=Slider(0,1,1)");
		GeoNumeric speed = add("speed=1");
		slider.setAnimationStep(speed);
		slider.setAnimationSpeedObject(speed);
		add("inv=2");
		add("speed=1/inv"); // turn speed into a dependent object
		assertThat(slider.getAnimationSpeedObject(), is(lookup("speed")));
		assertThat(slider.getAnimationStepObject(), is(lookup("speed")));
	}

	@Test
	void sliderSizeShouldBePreserved() throws CircularDefinitionException {
		GeoNumeric slider = add("a=Slider(-1,1,0.1)");
		add("v=50");
		GeoPoint position = add("(v,v)");
		slider.setStartPoint(position);
		slider.setSliderWidth(42, true);
		reload();
		slider = (GeoNumeric) lookup("a");
		assertEquals(42, slider.getSliderWidth(), .1);
	}

	/**
	 * @return matcher for inequalities
	 */
	static TypeSafeMatcher<GeoElementND> isForceInequality() {
		return new TypeSafeMatcher<>() {
			@Override
			protected boolean matchesSafely(GeoElementND item) {
				return item instanceof GeoFunction && ((GeoFunction) item).isForceInequality();
			}

			@Override
			public void describeTo(Description description) {
				description.appendText("Forced inequality");
			}
		};
	}

	@Test
	void redefineComplexToRealFunctionShouldWork() {
		add("h(x) = x + i");
		assertThat(lookup("h").getClass(), is(GeoSurfaceCartesian2D.class));
		add("h(x) = 2*x/2");
		assertThat(lookup("h").getClass(), is(GeoFunction.class));
	}

	@Test
	void redefineComplexToRealFunctionFromAVShouldWork() {
		EvalInfo evalInfo = EvalInfoFactory.getEvalInfoForAV(getApp());
		GeoElementND h = add("h(x) = x + i", evalInfo);
		assertThat(lookup("h").getClass(), is(GeoSurfaceCartesian2D.class));
		getKernel()
				.getAlgebraProcessor()
				.changeGeoElementNoExceptionHandling(h, "h(x) = 2x/2", evalInfo, true, null, null);
		assertThat(lookup("h").getClass(), is(GeoFunction.class));
	}

	@Test
	void internalAnglesShouldReloadWithRepetition() {
		add("countQuestion=42");
		add("SetValue(countQuestion,41)");
		add("A=(1,1)");
		add("B=(1,2)");
		add("C=(2,1)");
		add("D=(-1,0.5)");

		add("poly=Polygon({A,B,C,D})");
		add("InteriorAngles(poly)");
		// redefine
		add("poly=Polygon({A,B,C,D,A})");
		assertArrayEquals(
				new int[] {
					'c',
					'A',
					'B',
					'C',
					'D',
					'p',
					Unicode.alpha,
					Unicode.beta,
					Unicode.gamma,
					Unicode.delta,
					Unicode.epsilon
				},
				Arrays.stream(getApp().getGgbApi().getAllObjectNames())
						.mapToInt(s -> s.charAt(0))
						.toArray());
	}

	@Test
	void absPositionShouldSurviveRedefine() throws CircularDefinitionException {
		GeoText text = add("text=\"foo\"");
		add("a=3");
		text.setAbsoluteScreenLocActive(true);
		text.setStartPoint(getKernel()
				.getAlgebraProcessor()
				.evaluateToPoint("(a, 4)", TestErrorHandler.INSTANCE, false));
		add("text=a+\"foo\"");
		assertThat(
				((GeoText) lookup("text")).getStartPoint().getDefinition(StringTemplate.defaultTemplate),
				is("(a, 4)"));
	}

	@Test
	void absPositionStaticTextShouldSurviveRedefine() {
		GeoText text = add("text=\"foo\"");
		add("a=3");
		text.setAbsoluteScreenLocActive(true);
		text.setAbsoluteScreenLoc(200, 300);
		add("text=a+\"foo\"");
		GeoText modifiedText = (GeoText) lookup("text");
		assertThat(modifiedText.getStartPoint(), nullValue());
		assertThat(modifiedText.getAbsoluteScreenLocX(), is(200));
		assertThat(modifiedText.getAbsoluteScreenLocY(), is(300));
	}

	@Test
	void realWorldPositionShouldSurviveRedefine() throws CircularDefinitionException {
		GeoText text = add("text=\"foo\"");
		add("a=3");
		text.setAbsoluteScreenLocActive(false);
		text.setStartPoint(getKernel()
				.getAlgebraProcessor()
				.evaluateToPoint("(a, 4)", TestErrorHandler.INSTANCE, false));
		add("text=a+\"foo\"");
		assertThat(
				((GeoText) lookup("text")).getStartPoint().getDefinition(StringTemplate.defaultTemplate),
				is("(a, 4)"));
	}

	@Test
	void conicShouldNotBeFixedAfterReload() {
		Matcher<GeoElement> isFixed = hasProperty("fixed", GeoElement::isLocked, true);
		add("c:x^2+y^2=1");
		assertThat(lookup("c"), isFixed);
		add("SetFixed(c,false)");
		assertThat(lookup("c"), not(isFixed));
		reload();
		assertThat(lookup("c"), not(isFixed));
	}

	@Test
	void constructionOrderShouldNotChangeMuch() {
		add("f:x");
		add("a=1");
		add("b=2");
		add("l={a,b}");
		add("c=3");
		add("d=4");
		add("e=5");
		add("s=Sum(l)");
		// redefine
		assertEquals("f,a,b,l,c,d,e,s", String.join(",", getApp().getGgbApi().getAllObjectNames()));
		add("l={a,b,c}");
		assertEquals("f,a,b,c,l,d,e,s", String.join(",", getApp().getGgbApi().getAllObjectNames()));
	}

	@Test
	void constructionOrderShouldNotChangeMuchWithSiblings() {
		add("f:x");
		add("a=1");
		add("b=2");
		add("Intersect(x^2=a,y=b)"); // autolabel A
		add("c=3");
		add("d=4");
		add("e=5");
		add("s=Angle(A)");
		// redefine
		assertEquals("f,a,b,A,B,c,d,e,s", String.join(",", getApp().getGgbApi().getAllObjectNames()));
		add("A=Intersect(x^2=a,y=b+c)");
		assertEquals("f,a,b,c,A,B,d,e,s", String.join(",", getApp().getGgbApi().getAllObjectNames()));
	}

	@Test
	void equalShouldNotChangeType() {
		add("l={1}");
		add("b:l(1)==2");
		add("l={x}");
		reload();
		assertThat(lookup("b"), hasValue("false"));
	}

	@Test
	void simpleCopyShouldKeepType() {
		add("A=(1,1)");
		add("a:Line((0,0),A)");
		GeoElement copy = add("b:a");
		add("SetValue(A,(0,0))");
		assertSame(lookup("b"), copy);
		assertThat(copy, hasValue("?"));
	}

	@Test
	void variableOutputLengthOnLoad() {
		getKernel().setLoadingMode(true);
		add("Roots(sqrt(x^2)-2)");
		assertThat(lookup("B"), hasValue("(2, 0)"));
		add("B=42");
		assertThat(lookup("B"), hasValue("42"));
		assertThat(lookup("B_1"), hasValue("(2, 0)"));
	}

	@Test
	void reloadYConic() {
		add("f: y=x^2");
		t("f'", "(2 * x)");
		reload();
	}

	@Test
	void redefineYConic() {
		add("f:y=x^2");
		t("f'", "(2 * x)");
		add("f:y^2 + x = x^2");
		GeoElement derivative = lookup("f'");
		assertThat(derivative, hasValue("?"));
	}

	@Test
	void redefineSegmentShouldKeepLineStartAndEnd() {
		add("A=(0,0)");
		add("B=(1,0)");
		add("C=(0,2)");
		GeoSegment segment = add("s=Segment(A,B)");
		segment.setStartStyle(SegmentStyle.ARROW);
		segment.setEndStyle(SegmentStyle.CIRCLE);

		add("s=Segment(A,C)");

		GeoSegment redefined = (GeoSegment) lookup("s");
		assertEquals(SegmentStyle.ARROW, redefined.getStartStyle());
		assertEquals(SegmentStyle.CIRCLE, redefined.getEndStyle());
	}

	@ParameterizedTest
	@CsvSource(
			delimiter = ';',
			value = {"a; 1+", "a; (1,", "a; Circle(1, 2, 3, 4)", "b; 2a+", "b; 2b"})
	@Issue("APPS-7584")
	void failedRedefinitionShouldNotChangeConstruction(String label, String input) {
		add("a=1");
		add("b=2a");
		activateUndo();
		getKernel().initUndoInfo();
		app.storeUndoInfo();
		int undoHistorySize = getConstruction().getUndoManager().getHistorySize();
		String xml = app.getXML();
		ErrorAccumulator errors = new ErrorAccumulator();

		redefine(lookup(label), input, errors, result -> fail("rejected input reported as result"));

		assertNotEquals("", errors.getErrors());
		assertEquals(xml, app.getXML());
		assertEquals(undoHistorySize, getConstruction().getUndoManager().getHistorySize());
	}

	@Test
	@Issue("APPS-7584")
	void functionWithoutArgumentShouldNotBeReportedAsUnknownCommand() {
		checkError("1+sqrt()", "Please check your input");
	}

	@Test
	@Issue("APPS-7584")
	void circularRedefinitionShouldNotLeaveAlgorithmAttached() {
		add("a=1");
		GeoElement b = add("b=2a");
		redefine(b, "2b", new ErrorAccumulator(), null);
		assertTrue(b.getAlgorithmList().isEmpty());
	}

	@Test
	@Issue("APPS-7584")
	void syntaxErrorInRedefinitionShouldBeReportedLikeNewInput() {
		ErrorAccumulator redefinitionErrors = new ErrorAccumulator();
		redefine(add("a=1"), "1+", redefinitionErrors, null);
		ErrorAccumulator newInputErrors = new ErrorAccumulator();
		ap.processAlgebraCommandNoExceptionHandling("1+", false, newInputErrors, false, null);
		assertEquals(newInputErrors.getErrors(), redefinitionErrors.getErrors());
	}

	private void redefine(
			GeoElement geo, String input, ErrorHandler handler, AsyncOperation<GeoElementND> callback) {
		ap.changeGeoElementNoExceptionHandling(
				geo,
				input,
				EvalInfoFactory.getEvalInfoForRedefinition(getKernel(), geo, true),
				true,
				callback,
				handler);
	}
}
