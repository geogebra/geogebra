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

import static org.geogebra.editor.share.util.JavaKeyCodes.VK_BACK_SPACE;
import static org.geogebra.editor.share.util.JavaKeyCodes.VK_DELETE;
import static org.geogebra.editor.share.util.JavaKeyCodes.VK_DOWN;
import static org.geogebra.editor.share.util.JavaKeyCodes.VK_END;
import static org.geogebra.editor.share.util.JavaKeyCodes.VK_HOME;
import static org.geogebra.editor.share.util.JavaKeyCodes.VK_UP;

import java.util.Locale;

import org.geogebra.common.AppCommonFactory;
import org.geogebra.common.jre.headless.AppCommon;
import org.geogebra.common.main.PreviewFeature;
import org.geogebra.common.util.CommandSyntaxLookupImpl;
import org.geogebra.editor.share.input.KeyboardInputAdapter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.himamis.retex.renderer.share.platform.FactoryProvider;

class SumProductEditorTests {
	private static final Integer[] BEFORE_TEMPLATE = {0};
	private static final Integer[] AFTER_TEMPLATE = {1};
	private static final Integer[] START_VALUE_START = {0, 0, 0};
	private static final Integer[] START_VALUE_END = {3, 0, 0};
	private static final Integer[] END_VALUE_START = {0, 1, 0};
	private static final Integer[] END_VALUE_END = {1, 1, 0};
	private static final Integer[] EXPRESSION_START = {0, 2, 0};
	private static final Integer[] EXPRESSION_END = {1, 2, 0};

	private EditorChecker checker;

	@BeforeAll
	static void prepare() {
		if (FactoryProvider.getInstance() == null) {
			FactoryProvider.setInstance(new FactoryProviderCommon());
		}
	}

	@BeforeEach
	void setUp() {
		PreviewFeature.setPreviewFeaturesEnabled(true);
		AppCommon app = AppCommonFactory.create();
		checker = new EditorChecker(app);
		checker
				.getMathField()
				.getInternal()
				.getInputController()
				.setCommandSyntaxLookup(new CommandSyntaxLookupImpl(app));
	}

	@AfterEach
	void tearDown() {
		PreviewFeature.setPreviewFeaturesEnabled(false);
	}

	@ParameterizedTest
	@CsvSource(
			delimiterString = "->",
			value = {"Sum -> Sum(k^(2),k,1,5)", "Product -> Product(k^(2),k,1,5)"})
	void testTypingIntoInsertedTemplate(String command, String expected) {
		KeyboardInputAdapter.onCommandInput(checker.getMathField().getInternal(), command);
		checker
				.checkCaret(START_VALUE_START)
				.type("k=1")
				.typeKey(VK_UP)
				.type("5")
				.right(1)
				.type("k^2")
				.checkAsciiMath(expected);
	}

	@ParameterizedTest
	@CsvSource(
			delimiterString = "->",
			value = {
				"Sum( <Expression>, <Variable>, <Start Value>, <End Value> )		-> Sum(,k,,)",
				"Sum( <List> )														-> Sum(k)",
				"Product( <Expression>, <Variable>, <Start Value>, <End Value> )	-> Product(,k,,)",
				"Product( <List of Raw Data> )										-> Product(k)"
			})
	void testSuggestion(String syntax, String expected) {
		KeyboardInputAdapter.onKeyboardInput(checker.getMathField().getInternal(), syntax);
		checker.type("k").checkAsciiMath(expected);
	}

	@ParameterizedTest
	@CsvSource(
			delimiterString = "->",
			value = {
				"Sum(k^2,k,1,5)		-> Sum(k^(2),k,1,5)",
				"Sum(,k,,)			-> Sum(,k,,)",
				"Sum({1,2})			-> Sum({1,2})",
				"Product(k^2,k,1,5)	-> Product(k^(2),k,1,5)",
				"Product(,k,,)		-> Product(,k,,)",
				"Product({1,2})		-> Product({1,2})",
				"LeftSum(f,0,1,4)		-> LeftSum(f,0,1,4)",
				"1/LeftSum(f,0,1,4)		-> ((1)/(LeftSum(f,0,1,4)))",
				"1/DivisorsSum(12)		-> ((1)/(DivisorsSum(12)))",
				"2^LeftSum(f,0,1,4)		-> 2^(LeftSum(f,0,1,4))",
				"√LeftSum(f,0,1,4)		-> sqrt(LeftSum(f,0,1,4))",
			})
	void testParser(String input, String expected) {
		checker.parse(input).checkAsciiMath(expected);
	}

	@ParameterizedTest
	@ValueSource(strings = {"Sum", "Product"})
	void testClosingBracketInExpressionShouldNotLeaveTemplate(String command) {
		checker
				.parse(command + "(k+1,k,1,5)")
				.typeKey(VK_HOME)
				.right(4)
				.type(")")
				.checkAsciiMath(command + "((k)+1,k,1,5)");
	}

	@ParameterizedTest
	@ValueSource(strings = {"Sum", "Product"})
	void testClosingBracketAtEndOfExpressionShouldNotLeaveTemplate(String command) {
		checker
				.parse(command + "(k+1,k,1,5)")
				.typeKey(VK_END)
				.left(1)
				.type(")")
				.checkAsciiMath(command + "((k+1),k,1,5)");
	}

	@ParameterizedTest
	@CsvSource(
			delimiterString = "->",
			value = {
				"Sum(k,k,1,5)		-> \\sum\\limits_{k\\,=\\,1}^{5}k",
				"Product(k,k,1,5)	-> \\prod\\limits_{k\\,=\\,1}^{5}k"
			})
	void testTeX(String input, String expected) {
		checker.parse(input).checkLaTeX(expected);
	}

	@ParameterizedTest
	@ValueSource(strings = {"Sum", "Product"})
	void testHorizontalNavigationSkipsStartValue(String command) {
		checker
				.parse(command + "(k,k,1,5)")
				.typeKey(VK_HOME)
				.checkCaret(BEFORE_TEMPLATE)
				.right(1)
				.checkCaret(END_VALUE_START)
				.right(1)
				.checkCaret(END_VALUE_END)
				.right(1)
				.checkCaret(EXPRESSION_START)
				.right(1)
				.checkCaret(EXPRESSION_END)
				.right(1)
				.checkCaret(AFTER_TEMPLATE)
				.left(3)
				.checkCaret(END_VALUE_END);
	}

	@ParameterizedTest
	@ValueSource(strings = {"Sum", "Product"})
	void testNavigationFromStartValue(String command) {
		checker
				.parse(command + "(k,k,1,5)")
				.typeKey(VK_HOME)
				.typeKey(VK_DOWN)
				.checkCaret(START_VALUE_START)
				.left(1)
				.checkCaret(BEFORE_TEMPLATE)
				.typeKey(VK_DOWN)
				.right(3)
				.checkCaret(START_VALUE_END)
				.right(1)
				.checkCaret(EXPRESSION_START)
				.typeKey(VK_DOWN)
				.checkCaret(START_VALUE_END)
				.typeKey(VK_UP)
				.checkCaret(END_VALUE_END);
	}

	@ParameterizedTest
	@ValueSource(strings = {"Sum", "Product"})
	void testUpFromExponentDoesNotEnterTemplate(String command) {
		Integer[] exponentStart = {0, 0, 3};
		checker
				.parse(command + "(k,k,1,5)+x^(2)")
				.typeKey(VK_END)
				.left(2)
				.checkCaret(exponentStart)
				.typeKey(VK_UP)
				.checkCaret(exponentStart);
	}

	@ParameterizedTest
	@ValueSource(strings = {"Sum", "Product"})
	void testSelectionBecomesExpression(String command) {
		checker.parse("k^(2)").select(0, 2);
		KeyboardInputAdapter.onCommandInput(checker.getMathField().getInternal(), command);
		checker.checkAsciiMath(command + "(k^(2),,,)");
	}

	@ParameterizedTest
	@ValueSource(strings = {"Sum", "Product"})
	void testBackspaceDeletesEmptyTemplate(String command) {
		KeyboardInputAdapter.onCommandInput(checker.getMathField().getInternal(), command);
		checker.typeKey(VK_BACK_SPACE).checkCaret(BEFORE_TEMPLATE).checkAsciiMath("");
	}

	@ParameterizedTest
	@ValueSource(strings = {"Sum", "Product"})
	void testDeleteBeforeEmptyTemplateDeletesIt(String command) {
		KeyboardInputAdapter.onCommandInput(checker.getMathField().getInternal(), command);
		checker
				.typeKey(VK_HOME)
				.checkCaret(BEFORE_TEMPLATE)
				.typeKey(VK_DELETE)
				.checkCaret(BEFORE_TEMPLATE)
				.checkAsciiMath("");
	}

	@ParameterizedTest
	@ValueSource(strings = {"Sum", "Product"})
	void testBackspaceAtExpressionStartMovesToEndValue(String command) {
		checker
				.parse(command + "(k,k,1,5)")
				.typeKey(VK_HOME)
				.right(3)
				.checkCaret(EXPRESSION_START)
				.typeKey(VK_BACK_SPACE)
				.checkCaret(END_VALUE_END)
				.checkAsciiMath(command + "(k,k,1,5)");
	}

	@ParameterizedTest
	@ValueSource(strings = {"Sum", "Product"})
	void testBackspaceAtLimitStartMovesBeforeTemplate(String command) {
		checker
				.parse(command + "(k,k,1,5)")
				.typeKey(VK_HOME)
				.right(1)
				.checkCaret(END_VALUE_START)
				.typeKey(VK_BACK_SPACE)
				.checkCaret(BEFORE_TEMPLATE)
				.typeKey(VK_DOWN)
				.checkCaret(START_VALUE_START)
				.typeKey(VK_BACK_SPACE)
				.checkCaret(BEFORE_TEMPLATE)
				.checkAsciiMath(command + "(k,k,1,5)");
	}

	@ParameterizedTest
	@ValueSource(strings = {"Sum", "Product"})
	void testDeleteAtLimitEndMovesToExpression(String command) {
		checker
				.parse(command + "(k,k,1,5)")
				.typeKey(VK_HOME)
				.right(2)
				.checkCaret(END_VALUE_END)
				.typeKey(VK_DELETE)
				.checkCaret(EXPRESSION_START)
				.typeKey(VK_DOWN)
				.checkCaret(START_VALUE_END)
				.typeKey(VK_DELETE)
				.checkCaret(EXPRESSION_START)
				.checkAsciiMath(command + "(k,k,1,5)");
	}

	@ParameterizedTest
	@ValueSource(strings = {"Sum", "Product"})
	void testDeleteAtExpressionEndMovesAfterTemplate(String command) {
		checker
				.parse(command + "(k,k,1,5)")
				.typeKey(VK_END)
				.left(1)
				.checkCaret(EXPRESSION_END)
				.typeKey(VK_DELETE)
				.checkCaret(AFTER_TEMPLATE)
				.checkAsciiMath(command + "(k,k,1,5)");
	}

	@ParameterizedTest
	@ValueSource(strings = {"Sum", "Product"})
	void testDeleteBeforeTemplateEntersEndValue(String command) {
		checker
				.parse(command + "(k,k,1,5)")
				.typeKey(VK_HOME)
				.typeKey(VK_DELETE)
				.checkCaret(END_VALUE_START)
				.checkAsciiMath(command + "(k,k,1,5)");
	}

	@ParameterizedTest
	@ValueSource(strings = {"Sum", "Product"})
	void testBackspaceAfterTemplateEntersExpression(String command) {
		checker
				.parse(command + "(k,k,1,5)")
				.typeKey(VK_END)
				.typeKey(VK_BACK_SPACE)
				.checkCaret(EXPRESSION_END)
				.checkAsciiMath(command + "(k,k,1,5)");
	}

	@ParameterizedTest
	@CsvSource(
			delimiterString = "->",
			value = {
				"a=Sum(k^2,k,1,5)		-> a=Sum(k^(2),k,1,5)",
				"f(x)=Sum(x^k,k,1,5)	-> f(x)=Sum(x^(k),k,1,5)",
				"b=Sum({1,2})			-> b=Somme({1,2})", // NO-TYPO
				"c=Product(k^2,k,1,5)	-> c=Product(k^(2),k,1,5)",
				"g(x)=Product(x^k,k,1,5)	-> g(x)=Product(x^(k),k,1,5)",
				"d=Product({1,2})		-> d=Produit({1,2})"
			})
	void testEditingExistingSumOrProductInLocalizedApp(String input, String expected) {
		AppCommon app = AppCommonFactory.create();
		app.setLocale(Locale.FRENCH);
		String definition = app.getKernel()
				.getAlgebraProcessor()
				.processAlgebraCommand(input, false)[0]
				.toGeoElement()
				.getDefinitionForEditor();
		new EditorChecker(app).parse(definition).checkAsciiMath(expected);
	}
}
