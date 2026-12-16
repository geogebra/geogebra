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

package org.geogebra.common.kernel.implicit;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

import org.geogebra.common.BaseUnitTest;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.matrix.Coords;
import org.geogebra.editor.share.util.Unicode;
import org.geogebra.test.OrderingComparison;
import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.MockedConstruction;
import org.mockito.Mockito;
import org.mockito.ScopedMock;

class GeoImplicitCurveTest extends BaseUnitTest {

	@Test
	void toValueStringTest() {
		GeoElement implicit = add("sqrt(2)/sqrt(x)=4");
		assertThat(
				implicit.toValueString(StringTemplate.algebraTemplate),
				is("r(2) / r(x) = 4".replace('r', Unicode.SQUARE_ROOT)));
	}

	@Test
	void variableDegreeTest() {
		add("U=1");
		add("rho=1");
		add("c:(x^rho+y^rho)^(1/rho)=U");
		assertThat(add("pt=Intersect(c,x=0)"), hasValue("(0, 1)"));
		t("Delete(pt)");
		t("SetValue(rho,3)");
		assertThat(add("Intersect(c,x=0)"), hasValue("(0, 1)"));
	}

	@Test
	void polynomialShouldShowAsPlainTextInAlgebraView() {
		GeoImplicitCurve poly = add("0=x+y^4");
		poly.setToImplicit();
		assertThat(poly.isLaTeXDrawableGeo(), equalTo(false));
		GeoImplicitCurve nonPoly = add("0=sqrt(x)+y^4");
		nonPoly.setToImplicit();
		assertThat(nonPoly.isLaTeXDrawableGeo(), equalTo(true));
	}

	@Test
	void variableDegreeShouldNotChangeLayer() {
		add("a=1");
		add("c:x^a+y=1");
		add("SetLayer(a,2)");
		assertThat(lookup("c").getLayer(), equalTo(0));
		add("SetValue(a,3)");
		assertThat(lookup("c").getLayer(), equalTo(0));
	}

	@Test
	void shouldNotUseBigDecimal() {
		add("m=1");
		AtomicInteger counter = new AtomicInteger(0);
		MockedConstruction.MockInitializer<BigDecimal> init = (decimal, context) -> {
			Mockito.when(decimal.multiply(ArgumentMatchers.any())).thenReturn(decimal);
			Mockito.when(decimal.divide(ArgumentMatchers.any(), ArgumentMatchers.<RoundingMode>any()))
					.thenReturn(decimal);
			Mockito.when(decimal.divide(ArgumentMatchers.any(), ArgumentMatchers.<MathContext>any()))
					.thenReturn(decimal);
			Mockito.when(decimal.add(ArgumentMatchers.any())).thenReturn(decimal);
			Mockito.when(decimal.subtract(ArgumentMatchers.any())).thenReturn(decimal);
			Mockito.when(decimal.pow(ArgumentMatchers.anyInt())).thenReturn(decimal);
			counter.incrementAndGet();
		};
		try (ScopedMock ignored = Mockito.mockConstruction(BigDecimal.class, init)) {
			add("eq1: y^(2) = (sin(x))^(2) + ((sin(pi / 2) / (m^(2) + x^(2)) * (cos(m) + "
					+ "sin(m))^(2))) / tan((x^(2) + sin(pi / (16 + m^(2)))) / sec(m + x))");
		}
		assertThat(counter.get(), OrderingComparison.lessThan(100));
	}

	@Test
	@Issue("APPS-7750")
	void undefinedCurveShouldHaveValidVarString() {
		getApp().getGgbApi().evalXML("""
				<element type="implicitpoly" label="c">
					<show object="false" label="true" ev="4"/>
					<userinput show="false"/>
				</element>
				""");
		assertFalse(lookup("c").isDefined());
		assertEquals(
				"x, y", ((GeoImplicitCurve) lookup("c")).getVarString(StringTemplate.testTemplate));
	}

	@Test
	@Issue("APPS-7750")
	void freeCurveShouldBeDefined() {
		getApp().getGgbApi().evalXML("""
				<element type="implicitpoly" label="c">
					<show object="false" label="true" ev="4"/>
					<userinput show="false"/>
					<coefficients rep="array" data="[[-1,0,0,1],[0,0,0,0],[0,0,0,0],[1,0,0,0]]"/>
				</element>
				""");
		assertTrue(lookup("c").isDefined());
		assertEquals("x^3 + y^3 = 1", lookup("c").toValueString(StringTemplate.testTemplate));
	}

	@Test
	@Issue("APPS-8343")
	void redefinitionShouldWaitForPathUpdate() throws InterruptedException {
		GeoImplicitCurve curve = add("x^3 + y^3 = 1");
		GeoImplicitCurve other = add("x^4 + y^4 = 1");
		assertChangesOnlyAfterPathUpdate(curve, () -> curve.set(other));
	}

	@Test
	@Issue("APPS-8343")
	void translationShouldWaitForPathUpdate() throws InterruptedException {
		GeoImplicitCurve curve = add("x^3 + y^3 = 1");
		assertChangesOnlyAfterPathUpdate(curve, () -> curve.translate(new Coords(1, 2, 1)));
	}

	/**
	 * Holds the lock of the curve, as the render thread of the 3D view does while it updates the
	 * path, and runs the change on a second thread.
	 */
	private static void assertChangesOnlyAfterPathUpdate(GeoImplicitCurve curve, Runnable change)
			throws InterruptedException {
		String coefficients = Arrays.deepToString(curve.getCoeff());
		Thread changeThread = new Thread(change);
		synchronized (curve) {
			changeThread.start();
			long deadline = System.currentTimeMillis() + 10_000;
			while (changeThread.getState() != Thread.State.BLOCKED) {
				if (!changeThread.isAlive() || System.currentTimeMillis() > deadline) {
					fail("Curve changed without the lock of the curve");
				}
				Thread.yield();
			}
			assertEquals(coefficients, Arrays.deepToString(curve.getCoeff()));
		}
		changeThread.join();
		assertNotEquals(coefficients, Arrays.deepToString(curve.getCoeff()));
	}
}
