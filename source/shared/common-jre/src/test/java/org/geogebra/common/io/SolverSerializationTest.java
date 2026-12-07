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

import org.geogebra.common.main.PreviewFeature;
import org.geogebra.editor.share.catalog.TemplateCatalog;
import org.geogebra.editor.share.io.latex.ParseException;
import org.geogebra.editor.share.io.latex.Parser;
import org.geogebra.editor.share.serializer.SolverSerializer;
import org.geogebra.editor.share.tree.Formula;
import org.geogebra.editor.share.util.Unicode;
import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.himamis.retex.renderer.share.platform.FactoryProvider;

class SolverSerializationTest {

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

	private static void parsesToSolverInput(String input, String serialized) {
		Formula formula = parseForEditor(input);
		SolverSerializer serializer = new SolverSerializer();
		String result = serializer.serialize(formula);
		assertEquals(serialized, result);
	}

	@Test
	void solverInputs() {
		parsesToSolverInput("223^3", "[223^3]");
		parsesToSolverInput("(4/8)", "[4/8]");
		parsesToSolverInput("(4.5/8)", "[4.5/8]");
		parsesToSolverInput("nroot(16,4)", "root[16,4]");
		parsesToSolverInput("sqrt(2)", "sqrt[2]");
		parsesToSolverInput("|x|", "abs[x]");
		parsesToSolverInput("cbrt(4)", "root[4,3]");
		parsesToSolverInput("2 + 22243^3", "2 + [22243^3]");
		parsesToSolverInput("22^33", "[22^33]");
		parsesToSolverInput("sin(8)", "sin[8]");
		parsesToSolverInput("ln(8)", "ln[8]");
		parsesToSolverInput("(4 / 5)", "[4/5]");
		parsesToSolverInput("(1 +2/3 + sin(5))", "(1 +[2/3] + sin[5])");
		parsesToSolverInput("1+2-3*4/5 + sqrt(16) + 234^3", "1+2-3*[4/5] + sqrt[16] + [234^3]");
		parsesToSolverInput("(1+2-3*4/5) + sqrt(16) + 234^3", "(1+2-3*[4/5]) + sqrt[16] + [234^3]");
	}

	@Test
	void testExpr() {
		parsesToSolverInput("1 * 2", "1 * 2");
		parsesToSolverInput("1 == 2", "1 == 2");
		parsesToSolverInput("1 " + Unicode.PARALLEL + " 2", "1 " + Unicode.PARALLEL + " 2");
		parsesToSolverInput("1 = 2", "1 = 2");
		parsesToSolverInput("[1 * 2]", "[.1 * 2.]");
		parsesToSolverInput("(1 * 2)", "(1 * 2)");
	}

	@Test
	void testSqrt() {
		parsesToSolverInput("sqrt(x/(2+x))1^3", "sqrt[[x/2+x]][1^3]");
		parsesToSolverInput("sqrt(x/(2+x))  1^3", "sqrt[[x/2+x]]  [1^3]");
		parsesToSolverInput("sqrt(x/(2+x))+1^3", "sqrt[[x/2+x]]+[1^3]");
		parsesToSolverInput("sqrt(x + 1)", "sqrt[x + 1]");
		parsesToSolverInput("x sqrt(x + 1)", "x sqrt[x + 1]");
		parsesToSolverInput("nroot(x - 1,3)", "root[x - 1,3]");
	}

	@Test
	void testBrackets() {
		parsesToSolverInput("{1+2}^2+(1+2)^2+[1+2]^2", "[{.1+2.}^2]+[(1+2)^2]+[[.1+2.]^2]");
	}

	@Test
	void testMixedNumbers() {
		parsesToSolverInput("1/2 + 3" + Unicode.INVISIBLE_PLUS + "(1)/(2)", "[1/2] + [3 1/2]");
		parsesToSolverInput(
				"sqrt(x/(2+x))1" + Unicode.INVISIBLE_PLUS + "(2)/(3)", "sqrt[[x/2+x]][1 2/3]");
		parsesToSolverInput(
				"sqrt(x/(2+x))*1" + Unicode.INVISIBLE_PLUS + "(2)/(3)", "sqrt[[x/2+x]]*[1 2/3]");
		parsesToSolverInput("1/2 + 3 1 / 2", "[1/2] + [3 1/2]");
		parsesToSolverInput("-3 1 / 2", "-[3 1/2]");
		parsesToSolverInput("(1)/(3 1 / 2)", "[1/[3 1/2]]");
		parsesToSolverInput("sqrt(1 2/3)", "sqrt[[1 2/3]]");
		parsesToSolverInput("1 2 / 3", "[1 2/3]");
	}

	@Test
	void testRecurringDecimals() {
		parsesToSolverInput("1.23\u03054\u0305", "1.2[34]");
		parsesToSolverInput("4.34\u03055\u03056\u0305", "4.3[456]");
		parsesToSolverInput("7/2 + 1.23\u0305", "[7/2] + 1.2[3]");
	}

	@Test
	void testDiv() {
		parsesToSolverInput("1/n^2", "[1/[n^2]]");
		parsesToSolverInput("1/2", "[1/2]");
		parsesToSolverInput("1/2+3", "[1/2]+3");
		parsesToSolverInput("1/2" + Unicode.SUPERSCRIPT_3, "[1/[2^3]]");
		parsesToSolverInput("1/[2/3]", "[1/[.[2/3].]]");
		parsesToSolverInput("2/cos( x )", "[2/cos[ x ]]");
		parsesToSolverInput("x^2/ 3", "[[x^2]/3]");
		parsesToSolverInput("1/(2^3)", "[1/[2^3]]");
		parsesToSolverInput("1/2^3", "[1/[2^3]]");
		parsesToSolverInput("1/(2+3)", "[1/2+3]");
		parsesToSolverInput("1/ ((2+3)+4)", "[1/(2+3)+4]");
	}

	@Test
	void testPower() {
		parsesToSolverInput("[x ^ 2] ^3", "[[.[x ^2].] ^3]");
		parsesToSolverInput("x ^ 2", "[x ^2]");
		parsesToSolverInput("x^2^3", "[x^[2^3]]");
		parsesToSolverInput("x ^ 2 + 1", "[x ^2] + 1");
		parsesToSolverInput("x" + Unicode.SUPERSCRIPT_2 + Unicode.SUPERSCRIPT_3, "[x^23]");
		parsesToSolverInput(
				"x" + Unicode.SUPERSCRIPT_MINUS + Unicode.SUPERSCRIPT_2 + Unicode.SUPERSCRIPT_3, "[x^-23]");
		parsesToSolverInput(
				"1 + x" + Unicode.SUPERSCRIPT_MINUS + Unicode.SUPERSCRIPT_2 + Unicode.SUPERSCRIPT_3,
				"1 + [x^-23]");
		parsesToSolverInput("e^x*sin(x)", "[e^x]*sin[x]");
		parsesToSolverInput("e^(-10/x)*sin(x)", "[e^-[10/x]]*sin[x]");
	}

	@Test
	void testMultiply() {
		parsesToSolverInput("t (1,2)", "t (1,2)");
		parsesToSolverInput("t [1,2]", "t [.1,2.]");
		parsesToSolverInput("x x x", "x x x");
	}

	@Test
	void testLog() {
		parsesToSolverInput("log(x)", "log_[10][x]");
		parsesToSolverInput("log(10,x)", "log_[10][x]");
		parsesToSolverInput("log(2,x)", "log_[2][x]");
	}

	@Test
	void testParse() {
		parsesToSolverInput("[x^2]/(m^2)+y^2/n^2", "[[.[x^2].]/[m^2]]+[[y^2]/[n^2]]");
		parsesToSolverInput("4+x", "4+x");
		parsesToSolverInput("4-x", "4-x");
		parsesToSolverInput("4/x", "[4/x]");
		parsesToSolverInput("4*x", "4*x");

		parsesToSolverInput("(x+y)/(x-y)", "[x+y/x-y]");
		parsesToSolverInput("sqrt(x+y)", "sqrt[x+y]");
		parsesToSolverInput("sqrt(x)+2", "sqrt[x]+2");
	}

	@Test
	void latexParserUnitTestsSumsAndProducts() {
		parsesToSolverInput("1+2.3+3", "1+2.3+3");
		parsesToSolverInput("1+2*3", "1+2*3");
		parsesToSolverInput("1+2×3", "1+2*3"); // '1+2\\cdot3',
		parsesToSolverInput("1-2×3", "1-2*3"); //  '1-2 \\times 3
		parsesToSolverInput("1-2÷3", "1-2:3"); //  '1-2 \\div 3
	}

	@Test
	void latexParserUnitTestsVariablesAndNumbers() {
		parsesToSolverInput("a+b×C", "a+b*C"); // a+b \\times C
		parsesToSolverInput("aaa", "aaa"); // isn't serialized to a a a
		parsesToSolverInput("2a2", "2a2"); // isn't serialized to 2 a 2
		// parsesToSolverInput("2.1Segment 33", "2.1[33]");
	}

	@Test
	void latexParserUnitTestsBrackets() {
		parsesToSolverInput("(a+b)×c", "(a+b)*c"); // '\\left(a+b\\right) \\times c',
		parsesToSolverInput("((a+b))", "((a+b))"); // ((a+b))
		// \\left\\{\\left[\\left(x\\right)\\right]\\right\\}
		parsesToSolverInput("{[(x)]}", "{.[.(x).].}");
		parsesToSolverInput("2 (a)", "2 (a)"); // 2 (a)
	}

	@Test
	void latexParserUnitTestsFractionsAndMixedNumbers() {
		parsesToSolverInput("222" + Unicode.INVISIBLE_PLUS + "(1)/(2)", "[222 1/2]");
		parsesToSolverInput("2" + Unicode.INVISIBLE_PLUS + "(1)/(2)", "[2 1/2]");
		parsesToSolverInput("(1)/(2)", "[1/2]"); // \\frac{1}{2}
		parsesToSolverInput("(a)/(b)", "[a/b]"); // frac ab
		parsesToSolverInput("2+(1)/(2)", "2+[1/2]"); // 2+\\frac{1}{2}
		parsesToSolverInput("((a)/(b))/(c)", "[[a/b]/c]"); // \\frac{\\frac{a}{b}}{c}
	}

	@Test
	void latexParserUnitTestsPowers() {
		parsesToSolverInput("-3^4", "-[3^4]"); // -3^4'
		parsesToSolverInput("(-3)^-4", "[(-3)^-4]"); // (-3)^{-4}'
		parsesToSolverInput("3^4^5", "[3^[4^5]]"); // 3^4^5'
		parsesToSolverInput("3^((1)/(2))", "[3^[1/2]]"); // 3^\\frac{1}{2}'
		parsesToSolverInput("2+3*4^5*6+7", "2+3*[4^5]*6+7"); // 2+3*4^5*6+7'
	}

	@Test
	void latexParserUnitTestsRoots() {
		parsesToSolverInput("sqrt(4)", "sqrt[4]"); // \\sqrt 4
		parsesToSolverInput("2nroot(4,3)", "2root[4,3]"); // 2 \\sqrt[3] 4
		parsesToSolverInput("2^(nroot(1+2,3))", "[2^root[1+2,3]]"); // 2^\\sqrt[3]{1+2}
	}

	@Test
	void testImplicitMultiplication() {
		parsesToSolverInput("x(8)", "x(8)");
		parsesToSolverInput("x(x+1)", "x(x+1)");
		parsesToSolverInput("xxx(x)", "xxx(x)");
	}

	@Test
	@Issue("APPS-7936")
	void testConstants() {
		parsesToSolverInput(String.valueOf(Unicode.pi), "/pi/");
		parsesToSolverInput(String.valueOf(Unicode.EULER_CHAR), "/e/");
	}

	@Test
	@Issue("APPS-7936")
	void testGreekLetters() {
		// Lowercase
		parsesToSolverInput(String.valueOf(Unicode.alpha), "\\alpha");
		parsesToSolverInput(String.valueOf(Unicode.beta), "\\beta");
		parsesToSolverInput(String.valueOf(Unicode.gamma), "\\gamma");
		parsesToSolverInput(String.valueOf(Unicode.theta), "\\theta");
		parsesToSolverInput(String.valueOf(Unicode.lambda), "\\lambda");
		parsesToSolverInput(String.valueOf(Unicode.mu), "\\mu");
		parsesToSolverInput(String.valueOf(Unicode.omega), "\\omega");
		// Uppercase
		parsesToSolverInput(String.valueOf(Unicode.Delta), "\\Delta");
		parsesToSolverInput(String.valueOf(Unicode.Pi), "\\Pi");
		parsesToSolverInput(String.valueOf(Unicode.Sigma), "\\Sigma");
		parsesToSolverInput(String.valueOf(Unicode.Omega), "\\Omega");
	}

	@Test
	@Issue("APPS-7936")
	void testInequalities() {
		parsesToSolverInput("x" + Unicode.LESS_EQUAL + "2", "x<=2");
		parsesToSolverInput("x" + Unicode.GREATER_EQUAL + "2", "x>=2");
		parsesToSolverInput("1" + Unicode.LESS_EQUAL + "x" + Unicode.LESS_EQUAL + "2", "1<=x<=2");
		parsesToSolverInput("x" + Unicode.GREATER_EQUAL + "2", "x>=2");
	}

	@Test
	@Issue("APPS-7936")
	void testSymbolsInExpressions() {
		parsesToSolverInput("2" + Unicode.pi, "2/pi/");
		parsesToSolverInput("sin(" + Unicode.pi + ")", "sin[/pi/]");
		parsesToSolverInput(Unicode.EULER_CHAR + "+1", "/e/+1");
		parsesToSolverInput("2" + Unicode.alpha + "+" + Unicode.beta, "2\\alpha+\\beta");
		parsesToSolverInput("x" + Unicode.LESS_EQUAL + Unicode.pi, "x<=/pi/");
	}

	@Test
	@Issue("APPS-7936")
	void testPowersOfSymbols() {
		parsesToSolverInput(Unicode.pi + "^2", "[/pi/^2]");
		parsesToSolverInput(Unicode.EULER_CHAR + "^x", "[/e/^x]");
		parsesToSolverInput(Unicode.alpha + "^2", "[\\alpha^2]");
	}

	@Test
	@Issue("APPS-7936")
	void testSubscripts() {
		parsesToSolverInput("x_1", "x_1");
		parsesToSolverInput("x_{321}", "x_321");
		parsesToSolverInput("a_n", "a_n");
		parsesToSolverInput("x_1+x_2", "x_1+x_2");
		parsesToSolverInput("x_1^2", "[x_1^2]");
	}

	@Test
	@Issue("APPS-7936")
	void testTrigonometricFunctionsWithPower() {
		parsesToSolverInput("sin^(2)(x)", "[sin^2][x]");
		parsesToSolverInput("cos^(2)(x)", "[cos^2][x]");
		parsesToSolverInput("tan^(3)(x)", "[tan^3][x]");
	}

	@Test
	@Issue("APPS-7936")
	void testDegrees() {
		parsesToSolverInput("45" + Unicode.DEGREE_CHAR, "degree[45]");
		parsesToSolverInput("sin(30" + Unicode.DEGREE_CHAR + ")", "sin[degree[30]]");
	}

	@Test
	@Issue("APPS-7936")
	void testDerivative() {
		parsesToSolverInput("Derivative(x^2,x)", "diff[[x^2]/x]");
		parsesToSolverInput("Derivative(sin(t),t)", "diff[sin[t]/t]");
	}

	@AfterEach
	void tearDown() {
		PreviewFeature.setPreviewFeaturesEnabled(false);
	}

	@Test
	void testSum() {
		PreviewFeature.setPreviewFeaturesEnabled(true);
		parsesToSolverInput("Sum(k+1,k,1,5)", "Sum(k+1,k,1,5)");
		parsesToSolverInput("Sum(,k,,)", "Sum(,k,,)");
	}

	@Test
	void testProduct() {
		PreviewFeature.setPreviewFeaturesEnabled(true);
		parsesToSolverInput("Product(k+1,k,1,5)", "Product(k+1,k,1,5)");
		parsesToSolverInput("Product(,k,,)", "Product(,k,,)");
	}

	@Test
	@Issue("APPS-7936")
	void testIntegral() {
		parsesToSolverInput("Integral(x^2)", "prim[[x^2],x]");
		parsesToSolverInput("Integral(t^2,t)", "prim[[t^2],t]");
		parsesToSolverInput("Integral(x^2,1,2)", "int[1,2,[x^2],x]");
	}
}
