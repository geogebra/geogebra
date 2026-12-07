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

package org.geogebra.common.kernel.algos;

import static org.geogebra.common.BaseUnitTest.hasValue;
import static org.geogebra.test.TestStringUtil.unicode;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.List;

import org.geogebra.common.SuiteSubApp;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.arithmetic.IneqTree;
import org.geogebra.common.kernel.arithmetic.SymbolicMode;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoFunctionNVar;
import org.geogebra.common.kernel.geos.GeoList;
import org.geogebra.common.kernel.geos.GeoNumeric;
import org.geogebra.common.kernel.geos.GeoPoint;
import org.geogebra.common.kernel.geos.MoveGeos;
import org.geogebra.common.kernel.matrix.Coords;
import org.geogebra.common.main.PreviewFeature;
import org.geogebra.common.plugin.script.GgbScript;
import org.geogebra.common.util.MockedCasValues;
import org.geogebra.common.util.MockedCasValuesExtension;
import org.geogebra.test.BaseAppTestSetup;
import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

// Tabs in CsvSources/MockedCasValues
@ExtendWith(MockedCasValuesExtension.class)
class AlgoElementTest extends BaseAppTestSetup {
	@BeforeEach
	void setupApp() {
		setupApp(SuiteSubApp.G3D);
	}

	@AfterEach
	void tearDown() {
		PreviewFeature.setPreviewFeaturesEnabled(false);
	}

	@ParameterizedTest
	@CsvSource(
			delimiterString = "->",
			value = {
				"Integral(x,1,2)				-> \\int\\limits_{1}^{2}x\\,\\mathrm{d}x",
				"NIntegral(x,1,2)				-> \\int\\limits_{1}^{2}x\\,\\mathrm{d}x",
				"Integral(x)					-> \\int x\\,\\mathrm{d}x",
				"Integral(f,1,2)				-> \\int\\limits_{1}^{2}f\\,\\mathrm{d}n",
				"NIntegral(f,1,2)				-> \\int\\limits_{1}^{2}f\\,\\mathrm{d}n",
				"Integral(x, 1, 2, false)		-> \\int\\limits_{1}^{2}x\\,\\mathrm{d}x",
				"Integral(f)					-> \\int f\\,\\mathrm{d}n",
				"Sequence(Integral(x^k),k,1,2)	-> "
						+ "Sequence\\left(\\int x^{k}\\,\\mathrm{d}x, k, 1, 2 \\right)",
			})
	@Issue("APPS-4732")
	void latexIntegral(String cmd, String latex) {
		evaluate("f(n)=n^2");
		assertEquals(latex, evaluateGeoElement(cmd).getDefinition(StringTemplate.latexTemplate));
	}

	@ParameterizedTest
	@CsvSource(
			delimiterString = "->",
			value = {
				"IntegralSymbolic(x^2)		-> \\int x^{2}\\,\\mathrm{d}x",
				"IntegralSymbolic(cos(t),t)	-> "
						+ "\\int \\operatorname{cos} \\left( t \\right)\\,\\mathrm{d}t",
			})
	@MockedCasValues({
		"IntegralSymbolic(x²)			-> x^3 / 3",
		"IntegralSymbolic(cos(t), t)	-> sin(t)",
	})
	void latexIntegralSymbolic(String cmd, String latex) {
		setupApp(SuiteSubApp.CAS);
		assertEquals(latex, evaluateGeoElement(cmd).getDefinition(StringTemplate.latexTemplate));
	}

	@ParameterizedTest
	@CsvSource(
			delimiterString = "->",
			value = {
				// sum
				"Sum(n-k,n,1,3)			-> \\sum_{n=1}^{3}\\left(n - k \\right)",
				"Sum(n,n,1,3)			-> \\sum_{n=1}^{3}n",
				"Sum(n^k,n,1,3)			-> \\sum_{n=1}^{3}n^{k}",
				"Sum(sin(n),n,1,3)		-> \\sum_{n=1}^{3}\\operatorname{sin} \\left( n \\right)",
				// brackets before plus or minus
				"Sum(n,n,1,3)+1			-> \\left(\\sum_{n=1}^{3}n \\right) + 1",
				"Sum(n,n,1,3)-1			-> \\left(\\sum_{n=1}^{3}n \\right) - 1",
				"1+Sum(n,n,1,3)			-> 1 + \\sum_{n=1}^{3}n",
				"1+Sum(n,n,1,3)+2		-> \\left(1 + \\sum_{n=1}^{3}n \\right) + 2",
				"Product(n,n,1,3)+1		-> \\left(\\prod_{n=1}^{3}n \\right) + 1",
				"Product(n,n,1,3)-1		-> \\left(\\prod_{n=1}^{3}n \\right) - 1",
				"1+Product(n,n,1,3)		-> 1 + \\prod_{n=1}^{3}n",
				"1+Product(n,n,1,3)+2	-> \\left(1 + \\prod_{n=1}^{3}n \\right) + 2",
				"Integral(x^2,0,1)+1	-> \\int\\limits_{0}^{1}x^{2}\\,\\mathrm{d}x + 1",
				// brackets before exponent or factorial
				"Sum(n,n,1,3)^2			-> \\left(\\sum_{n=1}^{3}n \\right)^{2}",
				"Sum(n,n,1,3)!			-> \\left(\\sum_{n=1}^{3}n \\right)!",
				"Product(n,n,1,3)^2		-> \\left(\\prod_{n=1}^{3}n \\right)^{2}",
				"Product(n,n,1,3)!		-> \\left(\\prod_{n=1}^{3}n \\right)!",
				"Integral(x^2,0,1)^2	-> \\left(\\int\\limits_{0}^{1}x^{2}\\,\\mathrm{d}x \\right)^{2}",
				"Integral(x^2,0,1)!		-> \\left(\\int\\limits_{0}^{1}x^{2}\\,\\mathrm{d}x \\right)!",
			})
	void latexInSymbolicMode(String cmd, String latex) {
		getKernel().setSymbolicMode(SymbolicMode.SYMBOLIC_AV);
		assertEquals(latex, evaluateGeoElement(cmd).getDefinition(StringTemplate.latexTemplate));
	}

	@ParameterizedTest
	@CsvSource(
			delimiterString = "->",
			value = {
				// sum and product
				"Sum(n,n,1,3)				-> \\sum_{n=1}^{3}n",
				"Sum(n+1,n,1,3)				-> \\sum_{n=1}^{3}\\left(n + 1 \\right)",
				"Sum(x^n,n,1,3)				-> \\sum_{n=1}^{3}x^{n}",
				"Sum(x+k,k,1,3)				-> \\sum_{k=1}^{3}\\left(x + k \\right)",
				"Sum(x+y+k,k,1,3)			-> \\sum_{k=1}^{3}\\left(x + y + k \\right)",
				"2Sum(n,n,1,3)				-> 2 \\; \\sum_{n=1}^{3}n",
				"Product(n,n,1,3)			-> \\prod_{n=1}^{3}n",
				"Product(n+1,n,1,3)			-> \\prod_{n=1}^{3}\\left(n + 1 \\right)",
				"Product(x^n,n,1,3)			-> \\prod_{n=1}^{3}x^{n}",
				"Product(x+k,k,1,3)			-> \\prod_{k=1}^{3}\\left(x + k \\right)",
				"Product(x+y+k,k,1,3)		-> \\prod_{k=1}^{3}\\left(x + y + k \\right)",
				"2Product(n,n,1,3)			-> 2 \\; \\prod_{n=1}^{3}n",
				// brackets before plus or minus
				"Sum(n,n,1,3)+1				-> \\left(\\sum_{n=1}^{3}n \\right) + 1",
				"Sum(n,n,1,3)-1				-> \\left(\\sum_{n=1}^{3}n \\right) - 1",
				"1+Sum(n,n,1,3)				-> 1 + \\sum_{n=1}^{3}n",
				"1+Sum(n,n,1,3)+2			-> \\left(1 + \\sum_{n=1}^{3}n \\right) + 2",
				"2Sum(n,n,1,3)-1			-> \\left(2 \\; \\sum_{n=1}^{3}n \\right) - 1",
				"Product(n,n,1,3)+1			-> \\left(\\prod_{n=1}^{3}n \\right) + 1",
				"Product(n,n,1,3)-1			-> \\left(\\prod_{n=1}^{3}n \\right) - 1",
				"1+Product(n,n,1,3)			-> 1 + \\prod_{n=1}^{3}n",
				"1+Product(n,n,1,3)+2		-> \\left(1 + \\prod_{n=1}^{3}n \\right) + 2",
				"2Product(n,n,1,3)-1		-> \\left(2 \\; \\prod_{n=1}^{3}n \\right) - 1",
				"f(x)=Sum(x^k,k,1,3)+1		-> \\left(\\sum_{k=1}^{3}x^{k} \\right) + 1",
				"f(x)=Sum(x^k,k,1,3)-x		-> \\left(\\sum_{k=1}^{3}x^{k} \\right) - x",
				"f(x)=Product(x+k,k,1,3)+1	-> \\left(\\prod_{k=1}^{3}\\left(x + k \\right) \\right) + 1",
				"f(x,y)=Sum(x^k y,k,1,3)+1	-> \\left(\\sum_{k=1}^{3}\\left(x^{k} \\; y \\right) \\right) + 1",
				// brackets before multiplication
				"Sum(n,n,1,3)*2				-> \\left(\\sum_{n=1}^{3}n \\right) \\cdot 2",
				"Sum(n,n,1,3)*2+1			-> \\left(\\sum_{n=1}^{3}n \\right) \\cdot 2 + 1",
				"2Sum(n,n,1,3)*3			-> \\left(2 \\; \\sum_{n=1}^{3}n \\right) \\cdot 3",
				"Product(n,n,1,3)*2			-> \\left(\\prod_{n=1}^{3}n \\right) \\cdot 2",
				"Product(n,n,1,3)*2+1		-> \\left(\\prod_{n=1}^{3}n \\right) \\cdot 2 + 1",
				"2Product(n,n,1,3)*3		-> \\left(2 \\; \\prod_{n=1}^{3}n \\right) \\cdot 3",
				"f(x)=Sum(x^k,k,1,3)*2		-> \\left(\\sum_{k=1}^{3}x^{k} \\right) \\cdot 2",
				"f(x)=Product(x+k,k,1,3)*2	-> \\left(\\prod_{k=1}^{3}\\left(x + k \\right) \\right) \\cdot 2",
				// brackets before exponent or factorial
				"Sum(n,n,1,3)^2				-> \\left(\\sum_{n=1}^{3}n \\right)^{2}",
				"Sum(n,n,1,3)!				-> \\left(\\sum_{n=1}^{3}n \\right)!",
				"Product(n,n,1,3)^2			-> \\left(\\prod_{n=1}^{3}n \\right)^{2}",
				"Product(n,n,1,3)!			-> \\left(\\prod_{n=1}^{3}n \\right)!",
			})
	void latexSumAndProductInGraphing(String cmd, String latex) {
		PreviewFeature.setPreviewFeaturesEnabled(true);
		setupApp(SuiteSubApp.GRAPHING);
		assertEquals(latex, evaluateGeoElement(cmd).getDefinition(StringTemplate.latexTemplate));
	}

	@ParameterizedTest
	@CsvSource(
			delimiterString = "->",
			value = {
				"Integral(x^2,0,1)^2	-> \\left(\\int\\limits_{0}^{1}x^{2}\\,\\mathrm{d}x \\right)^{2}",
				"Integral(x^2,0,1)!		-> \\left(\\int\\limits_{0}^{1}x^{2}\\,\\mathrm{d}x \\right)!",
			})
	void latexIntegralAsPowerBaseOrFactorial(String cmd, String latex) {
		assertEquals(latex, evaluateGeoElement(cmd).getDefinition(StringTemplate.latexTemplate));
	}

	@ParameterizedTest
	@CsvSource(
			delimiterString = "->",
			value = {
				"Sum(n,n,1,3)^2		-> 6^{2}",
				"Sum(n,n,1,3)!		-> 6!",
				"Product(n,n,1,3)^2	-> 6^{2}",
				"Product(n,n,1,3)!	-> 6!",
			})
	void latexValueFormShouldNotWrapNumericResultInBrackets(String cmd, String expected) {
		setupApp(SuiteSubApp.GRAPHING);
		assertEquals(
				expected,
				evaluateGeoElement(cmd).getDefinition().toValueString(StringTemplate.latexTemplate));
	}

	@Test
	void isSinglePowerArgShouldNotThrowWhenAlgoClassNameIsNull() {
		GeoNumeric geo = new GeoNumeric(getKernel().getConstruction(), 1);
		AlgoElement algoWithNullClassName = new AlgoElement(getKernel().getConstruction()) {
			@Override
			protected void setInputOutput() {
				input = new GeoElement[0];
				setOnlyOutput(geo);
				setDependencies();
			}

			@Override
			public void compute() {
				// no-op
			}

			@Override
			public GetCommand getClassName() {
				return null;
			}
		};
		algoWithNullClassName.setInputOutput();
		assertTrue(StringTemplate.latexTemplate.isSinglePowerArg(geo, false));
	}

	@Test
	void testSequenceInequality() {
		evaluate("a: y<=x^(2) && y>= 0 && x>=0 && x<=1");
		GeoList list = evaluateGeoElement("{a(x+1,y), a(x+2,y)}");
		GeoList seq = evaluateGeoElement("l1=Sequence(a(x+i,y),i,1,2)");
		GeoList elements = evaluateGeoElement("{Element[l1,1], Element[l1,2]}");
		String listValue = list.toValueString(StringTemplate.defaultTemplate);
		assertThat(seq, hasValue(listValue));
		assertThat(elements, hasValue(listValue));
	}

	@Test
	void testSequenceIneqTree() {
		evaluate("a: y<=x^(2) && y>= 0 && x>=0 && x<=1");
		GeoList sequence = evaluateGeoElement("Sequence(a(x+i,y),i,1,2)");
		IneqTree inequalities1 = ((GeoFunctionNVar) sequence.get(0)).getIneqs();
		IneqTree inequalities2 = ((GeoFunctionNVar) sequence.get(1)).getIneqs();
		assertThat(
				inequalities1.getLeft().getLeft().getLeft().getIneq().getBorder(),
				hasValue(unicode("((x + 1)^2 - 0) / 1")));
		assertThat(
				inequalities2.getLeft().getLeft().getLeft().getIneq().getBorder(),
				hasValue(unicode("((x + 2)^2 - 0) / 1")));
	}

	@ParameterizedTest
	@CsvSource(
			delimiterString = "->",
			value = {
				"Integral(x-d,a,b)	-> \\int\\limits_{a}^{b}x - d\\,\\mathrm{d}x",
				"Integral(t-d,a,b)	-> \\int\\limits_{a}^{b}t - d\\,\\mathrm{d}d",
				"Integral(s-d,a,b)	-> \\int\\limits_{a}^{b}s - d\\,\\mathrm{d}d",
				"Integral(s-r,a,b)	-> \\int\\limits_{a}^{b}s - r\\,\\mathrm{d}r",
				"Integral(t-x,a,b)	-> \\int\\limits_{a}^{b}t - x\\,\\mathrm{d}x",
				"Integral(t,a,b)	-> \\int\\limits_{a}^{b}t\\,\\mathrm{d}t",
			})
	@Issue("APPS-5345")
	void latexIntegralShouldHaveCorrectDerivativeVariable(String cmd, String latex) {
		getKernel().setSymbolicMode(SymbolicMode.SYMBOLIC_AV);
		assertEquals(latex, evaluateGeoElement(cmd).getDefinition(StringTemplate.latexTemplate));
	}

	@Test
	@Issue("APPS-5423")
	void testAlgoDependentPointShouldNotUpdateEndlessly() {
		GeoPoint p = evaluateGeoElement("(1, 1)");
		AlgoDependentPoint algo = new AlgoDependentPoint(p.getConstruction(), p.getDefinition(), false);
		p.getLocateableList().add(new GeoNumeric(getKernel().getConstruction(), 0));
		p.getLocateableList().get(0).getAlgoUpdateSet().add(algo);
		algo.setOutput(new GeoElement[] {p});

		try {
			algo.update();
		} catch (StackOverflowError e) {
			fail("This StackOverflowError should not be possible!");
		}
	}

	@Test
	@Issue("APPS-5423")
	void testUnlabeledRandomGeosCanBeUpdatedMultipleTimesWithinAlgoUpdate() {
		GeoPoint pointA = evaluateGeoElement("A = (1, 1)");
		evaluate("B = (2, 2)");
		GeoElement poly = evaluateGeoElement("Polygon(A, B, 4)");
		poly.setUpdateScript(new GgbScript(getApp(), "SetValue(A, (1,1))\nSetValue(B, (2, 2))"));
		MoveGeos.moveObjects(
				List.of(pointA), new Coords(1, 1), null, null, getApp().getActiveEuclidianView());
		assertThat(poly, hasValue("2"));
	}
}
