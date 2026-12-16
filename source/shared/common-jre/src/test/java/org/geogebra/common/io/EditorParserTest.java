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

package org.geogebra.common.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.geogebra.common.AppCommonFactory;
import org.geogebra.common.jre.headless.AppCommon;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.arithmetic.ExpressionNode;
import org.geogebra.common.kernel.arithmetic.FunctionVariable;
import org.geogebra.common.plugin.Operation;
import org.geogebra.editor.share.catalog.TemplateCatalog;
import org.geogebra.editor.share.editor.EditorFeatures;
import org.geogebra.editor.share.editor.MathFieldInternal;
import org.geogebra.editor.share.io.latex.ParseException;
import org.geogebra.editor.share.io.latex.Parser;
import org.geogebra.editor.share.serializer.GeoGebraSerializer;
import org.geogebra.editor.share.serializer.TeXSerializer;
import org.geogebra.editor.share.tree.ArrayNode;
import org.geogebra.editor.share.tree.Formula;
import org.geogebra.editor.share.util.Unicode;
import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.himamis.retex.renderer.share.TeXFormula;
import com.himamis.retex.renderer.share.platform.FactoryProvider;

class EditorParserTest {

	/**
	 * Reset LaTeX factory
	 */
	@BeforeAll
	static void prepare() {
		if (FactoryProvider.getInstance() == null) {
			FactoryProvider.setInstance(new FactoryProviderCommon());
		}
	}

	private static Formula parseForEditor(String input) {
		try {
			Parser parser = new Parser(new TemplateCatalog());
			return parser.parse(input);
		} catch (ParseException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void assertParsesAs(String input, String serialized) {
		Formula formula = parseForEditor(input);
		GeoGebraSerializer serializer = new GeoGebraSerializer(null);
		String result = serializer.serialize(formula);
		assertEquals(serialized, result);
	}

	private static void assertParsesAsPreview(String input, String serialized) {
		Formula formula = parseForEditor(input);
		GeoGebraSerializer serializer = new GeoGebraSerializer(null);
		serializer.setSkipTrailingOperator(true);
		String result = serializer.serialize(formula);
		assertEquals(serialized, result);
	}

	@ParameterizedTest
	@ValueSource(strings = {"+", "-", "*"})
	@Issue("APPS-7810")
	void shouldSkipTrailingOperatorOutsideText(String operator) {
		assertParsesAsPreview("2" + operator, "2");
		assertParsesAsPreview("sin(2" + operator + ")", "sin(2)");
		assertParsesAsPreview("\"text" + operator + "\"", "\"text" + operator + "\"");
	}

	@Test
	@Issue("APPS-7810")
	void shouldKeepOperatorsThatAreNotTrailing() {
		assertParsesAsPreview("-2+3*4", "-2+3*4");
		assertParsesAsPreview("(1+,2)", "(1+,2)");
	}

	@Test
	@Issue("APPS-7810")
	void trailingOperatorShouldOnlyBeSkippedInPreviewText() {
		EditorChecker checker = new EditorChecker(AppCommonFactory.create());
		MathFieldInternal editor = checker.getMathField().getInternal();
		editor.parse("2+");
		assertEquals("2+", editor.getText());
		assertEquals("2", editor.getPreviewText());
	}

	@Test
	void trigonometricFunctionPowerTest() {
		String cosOverExponential = "((cos(x))/(e^(3t)))";
		assertParsesAs("cos(x)/e^(3t)", cosOverExponential);

		String oneOverCosPower = "((1)/(cos^(4)(x)))";
		assertParsesAs("1/cos^(4)(x)", oneOverCosPower);
		assertParsesAs("1/cos" + Unicode.SUPERSCRIPT_4 + "(x)", oneOverCosPower);

		String cosSquaredTimesFraction = "cos^(2)(x)((sin(x))/(x))";
		assertParsesAs("cos^(2)(x)sin(x)/x", cosSquaredTimesFraction);
		assertParsesAs("cos" + Unicode.SUPERSCRIPT_2 + "(x)sin(x)/x", cosSquaredTimesFraction);

		String expArctan = "e^(tan^(-1)(1))";
		assertParsesAs("e^(tan^(-1)(1))", expArctan);
		assertParsesAs("e^(tan" + Unicode.SUPERSCRIPT_MINUS_ONE_STRING + "(1))", expArctan);

		String xToArcsin = "x^(sin^(-1)(x))";
		assertParsesAs("x^(sin^(-1)(x))", xToArcsin);
		assertParsesAs("x^(sin" + Unicode.SUPERSCRIPT_MINUS_ONE_STRING + "(x))", xToArcsin);
	}

	@Test
	void subscriptTest() {
		assertParsesAs("a_{1,2}", "a_{1,2}");
	}

	@Test
	void absoluteValuesUsingVerticalBarsTest() {
		assertParsesAs("|x|", "abs(x)");
		assertParsesAs("|1|+|2|", "abs(1)+abs(2)");
		assertParsesAs("|x-|3||", "abs(x-abs(3))");
		assertParsesAs("||x-3| - 4|", "abs(abs(x-3) - 4)");
		assertParsesAs("|1-|2-|3|||", "abs(1-abs(2-abs(3)))");
		assertParsesAs("|||1| - 2| - 3|", "abs(abs(abs(1) - 2) - 3)");
	}

	@Test
	@Issue("APPS-8179")
	void absoluteValuesInNestedContainersTest() {
		assertParsesAs("{|x|,|y|}", "{abs(x),abs(y)}");
		assertParsesAs("{1,|2|,3}", "{1,abs(2),3}");
		assertParsesAs("(|x|,|y|)", "(abs(x),abs(y))");
		assertParsesAs("|x|,|y|", "abs(x),abs(y)");
		assertParsesAs("f(|x|)", "f(abs(x))");
		assertParsesAs("[|x|]", "[abs(x)]");
		assertParsesAs("|(|x|)|", "abs((abs(x)))");
	}

	@Test
	@Issue("APPS-8179")
	void absoluteValuesInExponentsAndFractionsTest() {
		assertParsesAs("2^|x|", "2^(abs(x))");
		assertParsesAs("|x|^2", "abs(x)^(2)");
		assertParsesAs("e^|x|+1", "e^(abs(x))+1");
		assertParsesAs("|x|/|y|", "((abs(x))/(abs(y)))");
	}

	@Test
	@Issue("APPS-8179")
	void longListTest() {
		StringBuilder input = new StringBuilder("{");
		int size = 300000;
		for (int i = 1; i <= size; i++) {
			if (i > 1) {
				input.append(',');
			}
			input.append(i);
		}
		input.append('}');
		Formula formula = parseForEditor(input.toString());
		ArrayNode list = (ArrayNode) formula.getRootNode().getChild(0);
		assertEquals(size, list.size());
		String lastElement =
				GeoGebraSerializer.serialize(list.getChild(size - 1), (EditorFeatures) null);
		assertEquals("300000", lastElement);
	}

	@ParameterizedTest
	@ValueSource(strings = {"\"|\"", "\"||\"", "text1=TableText({{1,3},{2,2},{3,1}},\"|_ll\")"})
	@Issue("APPS-8095")
	void verticalBarsInQuotedTextAreNotAbsoluteValueDelimiters(String input) {
		assertParsesAs(input, input);
	}

	@Test
	@Issue("APPS-8095")
	void quotedVerticalBarsDoNotAffectAbsoluteValueBalancing() {
		assertParsesAs("|1|+\"|\"", "abs(1)+\"|\"");
		assertParsesAs("|1+\"|\"", "abs(1+\"|\")");
	}

	@Test
	@Issue("APPS-8095")
	void failedParseDoesNotAffectSubsequentAbsoluteValues() throws ParseException {
		Parser parser = new Parser(new TemplateCatalog());
		assertThrows(ParseException.class, () -> parser.parse("|1+)"));
		Formula formula = parser.parse("|2|");
		assertEquals("abs(2)", new GeoGebraSerializer(null).serialize(formula));
	}

	@Test
	void unicodeSqrtParseTest() {
		assertParsesAs(
				"r(2) / r(x) = 4".replace('r', Unicode.SQUARE_ROOT), "((sqrt(2))/(sqrt(x))) = 4");
		assertParsesAs("r2 / rx = 4".replace('r', Unicode.SQUARE_ROOT), "((sqrt(2))/(sqrt(x))) = 4");
	}

	@Test
	void mixedNumber() {
		assertParsesAs(
				"3" + Unicode.INVISIBLE_PLUS + "(1)/(2)", "(3" + Unicode.INVISIBLE_PLUS + "(1)/(2))");
		assertParsesAs("3 1/2", "(3 " + Unicode.INVISIBLE_PLUS + "(1)/(2))");
		assertParsesAs("-4 1/3", "-(4 " + Unicode.INVISIBLE_PLUS + "(1)/(3))");
		assertParsesAs(
				"-7" + Unicode.INVISIBLE_PLUS + "(2)/(3)", "-(7" + Unicode.INVISIBLE_PLUS + "(2)/(3))");
		assertParsesAs("sqrt(3 1/2)", "sqrt((3 " + Unicode.INVISIBLE_PLUS + "(1)/(2)))");
	}

	@Test
	@Issue("APPS-8355")
	void mixedNumberAsFunctionName() {
		assertParsesAs("((mixedNumber(1)))", "((mixedNumber(1)))");
	}

	@Test
	void recurringDecimal() {
		assertParsesAs("1.23\u03054\u0305", "1.23\u03054\u0305");
		assertParsesAs("4.34\u03055\u03056\u0305", "4.34\u03055\u03056\u0305");
		assertParsesAs("7.9\u0305 / 2", "((7.9\u0305)/(2))");
		assertParsesAs("1.23\u0305 + 2", "1.23\u0305 + 2");
		assertParsesAs("1.23\u0305 * 1/2", "1.23\u0305 * ((1)/(2))");
		assertParsesAs("1.87\u0305 - 0.5", "1.87\u0305 - 0.5");
	}

	@Test
	void pointTemplate() {
		assertParsesAs("$point(1,2)", "$point(1,2)");
		assertParsesAs("$pointAt(1,3)", "$pointAt(1,3)");
	}

	@Test
	void symbolLaTeXShouldParse() {
		AppCommon appCommon = AppCommonFactory.create();
		Kernel kernel = appCommon.getKernel();
		FunctionVariable varX = new FunctionVariable(kernel, "x");
		for (Operation op : Operation.values()) {
			ExpressionNode node = new ExpressionNode(kernel, varX, op, varX);
			if (isSpecialOperation(op)) {
				continue;
			}
			Formula editable = parseForEditor(node.toString(StringTemplate.editorTemplate));
			TeXFormula formula = new TeXFormula(TeXSerializer.serialize(editable.getRootNode()));
			assertNotNull(formula.root);
		}
	}

	/**
	 * @return whether operation requires special argument types
	 */
	private boolean isSpecialOperation(Operation op) {
		return op == Operation.IF_LIST
				|| op == Operation.DOLLAR_VAR_COL
				|| op == Operation.DOLLAR_VAR_ROW
				|| op == Operation.DOLLAR_VAR_ROW_COL
				|| op == Operation.INVISIBLE_PLUS;
	}
}
