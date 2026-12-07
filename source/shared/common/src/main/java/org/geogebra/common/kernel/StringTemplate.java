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

package org.geogebra.common.kernel;

import java.util.function.BiPredicate;
import java.util.function.Function;

import org.geogebra.common.cas.GeoGebraCAS;
import org.geogebra.common.export.MathmlTemplate;
import org.geogebra.common.factories.FormatFactory;
import org.geogebra.common.kernel.algos.AlgoElement;
import org.geogebra.common.kernel.arithmetic.Command;
import org.geogebra.common.kernel.arithmetic.Equation;
import org.geogebra.common.kernel.arithmetic.ExpressionNode;
import org.geogebra.common.kernel.arithmetic.ExpressionNodeConstants;
import org.geogebra.common.kernel.arithmetic.ExpressionValue;
import org.geogebra.common.kernel.arithmetic.FunctionVariable;
import org.geogebra.common.kernel.arithmetic.FunctionalNVar;
import org.geogebra.common.kernel.arithmetic.MinusOne;
import org.geogebra.common.kernel.arithmetic.MySpecialDouble;
import org.geogebra.common.kernel.arithmetic.MyVecNDNode;
import org.geogebra.common.kernel.arithmetic.NumberValue;
import org.geogebra.common.kernel.geos.GeoDummyVariable;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoNumeric;
import org.geogebra.common.main.Localization;
import org.geogebra.common.main.PreviewFeature;
import org.geogebra.common.main.ScreenReader;
import org.geogebra.common.main.settings.GeneralSettings;
import org.geogebra.common.plugin.Operation;
import org.geogebra.common.util.DoubleUtil;
import org.geogebra.common.util.EngineeringNotationString;
import org.geogebra.common.util.NumberFormatAdapter;
import org.geogebra.common.util.ScientificFormatAdapter;
import org.geogebra.common.util.StringUtil;
import org.geogebra.common.util.debug.Log;
import org.geogebra.editor.share.util.Unicode;
import org.jspecify.annotations.Nullable;

/**
 * StringTemplate provides a container for all settings we might need when
 * serializing ExpressionValues to screen / XML / CAS input / export.
 *
 * @author Zbynek Konecny
 */
public class StringTemplate implements ExpressionNodeConstants {

	// rounding hack, see Kernel.format()
	private static final String RAD = "rad";
	private static final String LATEX_THICK_SPACE = "\\;";

	private final String name;

	private StringType stringType;
	private boolean internationalizeDigits;

	// form to serialise "pi" to
	private String printFormPI;

	// form to serialise sqrt(-1) to
	private String printFormImaginary;

	private ScientificFormatAdapter sf;
	private NumberFormatAdapter nf;
	private boolean forceSF;
	private boolean forceNF;
	private boolean allowMoreDigits;
	private boolean useRealLabels;
	private boolean useSimplifications;
	private boolean omitZeroCoefficient;
	private boolean allowCoefficientSimplification = true;

	private boolean changeArcTrig = true;

	private boolean localizeCmds;
	private boolean usePrefix;
	/**
	 * Using surd does not work in combination with the Solve command
	 */
	private boolean useSurdForFractionalPowers = true;

	private boolean questionMarkForNaN = true;

	private boolean numeric = true;

	private boolean niceQuotes = false;
	private boolean printsUnicodeSqrt = false;

	private boolean shouldPrintMethodsWithParenthesis;
	private boolean forEditorParser = false;
	private boolean omitSpaceInCoefficientProducts = false;
	private boolean allowShortLhs = true;
	private boolean allowPiHack = true;
	private boolean supportsFractions = true;
	private char pointCoordBar = '|';
	private boolean usePointTemplate = true;
	private boolean usePiecewiseTemplate = false;
	private boolean displayStyle;
	private boolean displayEngineeringNotation = false;

	/**
	 * Default template, but do not localize commands
	 */
	public static final StringTemplate noLocalDefault = new StringTemplate("nonLocalDefault");

	static {
		noLocalDefault.localizeCmds = false;
	}

	private static final double[] precisions = new double[] {
		5E-1, 5E-2, 5E-3, 5E-4, 5E-5, 5E-6, 5E-7, 5E-8, 5E-9, 5E-10, 5E-11, 5E-12, 5E-13, 5E-14, 5E-15,
		5E-16, 5E-17
	};

	/**
	 * Template which prints numbers with maximal precision and adds prefix to
	 * variables (ggbtmpvar)
	 */
	public static final StringTemplate prefixedDefault = new StringTemplate("prefixedDefault");

	static {
		prefixedDefault.localizeCmds = false;
		prefixedDefault.internationalizeDigits = false;
		prefixedDefault.usePrefix = true;
		prefixedDefault.allowMoreDigits = true;
		prefixedDefault.sf = FormatFactory.getPrototype().getScientificFormat(15, 20, false);
	}

	/**
	 * Template which prints numbers with maximal precision and adds prefix to
	 * variables ({@link Kernel#TMP_VARIABLE_PREFIX})
	 */
	public static final StringTemplate prefixedDefaultSF = new StringTemplate("prefixedDefaultSF");

	static {
		prefixedDefaultSF.localizeCmds = false;
		prefixedDefaultSF.internationalizeDigits = false;
		prefixedDefaultSF.usePrefix = true;
		prefixedDefaultSF.forceSF = true;
		prefixedDefaultSF.allowMoreDigits = true;
		prefixedDefaultSF.sf = FormatFactory.getPrototype().getScientificFormat(15, 20, false);
	}

	/**
	 * GeoGebra string type, internationalize digits
	 */
	public static final StringTemplate defaultTemplate = new StringTemplate("defaultTemplate");

	/**
	 * Template which prints original construction's labels
	 */
	public static final StringTemplate realTemplate = new StringTemplate("realTemplate");

	static {
		realTemplate.useRealLabels = true;
	}

	/**
	 * Template which prints original construction's labels
	 */
	public static final StringTemplate algebraTemplate = new StringTemplate("algebraTemplate");

	static {
		algebraTemplate.niceQuotes = true;
		algebraTemplate.allowPiHack = false;
		algebraTemplate.printsUnicodeSqrt = true;
	}

	/**
	 * GeoGebra string type for axes, internationalize digits, no pi hack
	 */
	public static final StringTemplate axesTemplate = new StringTemplate("axesTemplate");

	static {
		axesTemplate.allowPiHack = false;
	}

	/**
	 * LaTeX string type, do not internationalize digits
	 */
	public static final StringTemplate latexTemplate = new StringTemplate("latexTemplate");

	static {
		latexTemplate.setType(StringType.LATEX);
		latexTemplate.allowPiHack = false;
	}

	/**
	 * JLaTeXMath latex template
	 */
	public static final StringTemplate latexTemplateJLM = new StringTemplate("latexTemplate") {

		@Override
		public String escapeString(String string) {
			return string
					.replaceAll("\\\\", "\\\\backslash ")
					.replaceAll("([&%$#{}_])", "\\\\$1")
					.replaceAll("~", "\u223C ")
					.replaceAll("\\^", "\\\\^{\\ } ");
		}
	};

	static {
		latexTemplateJLM.setType(StringType.LATEX);
	}

	/**
	 * LaTeX template for CAS; like LaTeX template but do not substitute
	 * 3.1415926535 by pi
	 */
	public static final StringTemplate latexTemplateCAS = new StringTemplate("latexTemplate");

	static {
		latexTemplateCAS.setType(StringType.LATEX);
		latexTemplateCAS.allowPiHack = false;
	}

	/**
	 * MathML string type, do not internationalize digits
	 */
	public static final StringTemplate mathmlTemplate = new StringTemplate("mathmlTemplate");

	static {
		mathmlTemplate.setType(StringType.CONTENT_MATHML);
	}

	/**
	 * LibreOffice string type, do not internationalize digits
	 */
	public static final StringTemplate libreofficeTemplate =
			new StringTemplate("libreOfficeTemplate");

	static {
		libreofficeTemplate.setType(StringType.LIBRE_OFFICE);
	}

	/**
	 * For printing CAS Expressions nicely
	 */
	public static final StringTemplate casPrintTemplate = new StringTemplate("casPrintTemplate");

	static {
		casPrintTemplate.internationalizeDigits = true;
		casPrintTemplate.allowPiHack = false;
		casPrintTemplate.numeric = false;
		casPrintTemplate.usePrefix = false;
		casPrintTemplate.forceNF = true;
		casPrintTemplate.localizeCmds = true;
		casPrintTemplate.setType(StringType.GEOGEBRA);
		casPrintTemplate.nf = FormatFactory.getPrototype().getNumberFormat(15);
	}

	/**
	 * giac string type, do not internationalize digits
	 */
	public static final StringTemplate giacTemplate = new StringTemplate("giacTemplate");

	static {
		giacTemplate.internationalizeDigits = false;
		giacTemplate.numeric = false;
		giacTemplate.usePrefix = false;
		giacTemplate.forceNF = true;
		giacTemplate.localizeCmds = false;
		giacTemplate.setType(StringType.GIAC);
		giacTemplate.nf = FormatFactory.getPrototype().getNumberFormat(15);
	}

	/**
	 * Same as giacTemplate. We check object equality to this in
	 * StringUtil.wrapInExact which is just a hack. TODO
	 */
	public static final StringTemplate giacTemplateInternal = new StringTemplate("giacTemplateMini");

	static {
		giacTemplateInternal.internationalizeDigits = false;
		giacTemplateInternal.numeric = false;
		giacTemplateInternal.usePrefix = false;
		giacTemplateInternal.forceNF = true;
		giacTemplateInternal.localizeCmds = false;
		giacTemplateInternal.setType(StringType.GIAC);
		giacTemplateInternal.nf = FormatFactory.getPrototype().getNumberFormat(15);
	}

	/**
	 * XML string type, do not internationalize digits
	 */
	public static final StringTemplate xmlTemplate = new StringTemplate("xmlTemplate") {
		@Override
		public int getCoordStyle(int coordStyle) {
			return Kernel.COORD_STYLE_DEFAULT;
		}
	};

	static {
		xmlTemplate.forceSF = true;
		xmlTemplate.allowMoreDigits = true;
		xmlTemplate.internationalizeDigits = false;
		xmlTemplate.setType(StringType.GEOGEBRA_XML);
		xmlTemplate.localizeCmds = false;
		xmlTemplate.sf = FormatFactory.getPrototype().getScientificFormat(15, 20, false);
		xmlTemplate.questionMarkForNaN = false;
		xmlTemplate.changeArcTrig = false;
		xmlTemplate.allowCoefficientSimplification = false;
		xmlTemplate.useSimplifications = false;
		xmlTemplate.omitZeroCoefficient = false;
	}

	/**
	 * XML string type, do not internationalize digits
	 */
	public static final StringTemplate casCopyTemplate = new StringTemplate("casCopyTemplate") {
		@Override
		public int getCoordStyle(int coordStyle) {
			return Kernel.COORD_STYLE_DEFAULT;
		}
	};

	static {
		casCopyTemplate.forceSF = true;
		casCopyTemplate.allowMoreDigits = true;
		casCopyTemplate.internationalizeDigits = false;
		casCopyTemplate.setType(StringType.GEOGEBRA_XML);
		casCopyTemplate.localizeCmds = false;
		casCopyTemplate.sf = FormatFactory.getPrototype().getScientificFormat(15, 20, false);
		casCopyTemplate.questionMarkForNaN = true;
		casCopyTemplate.changeArcTrig = false;
	}

	/**
	 * for input bar; same as default, but increases precision to
	 * MIN_EDITING_PRINT_PRECISION
	 */
	public static final StringTemplate editTemplate = new StringTemplate("editTemplate");

	/**
	 * for input bar; same as default, but adds some extra helper symbols
	 */
	public static final StringTemplate editorTemplate = new StringTemplate("editorTemplate");

	public static final StringTemplate inputBoxTemplate = new StringTemplate("inputBoxTemplate");

	/*
	 * For simplicity make this static now and see in the future whether we will
	 * need more engines in one app
	 */
	static {
		initForEditing(editTemplate);
		editTemplate.changeArcTrig = false;
		initForEditing(editorTemplate);
		editorTemplate.forEditorParser = true;
		editorTemplate.pointCoordBar = ',';
		editorTemplate.usePiecewiseTemplate = true;
		initForEditing(inputBoxTemplate);
		inputBoxTemplate.forEditorParser = true;
		inputBoxTemplate.omitSpaceInCoefficientProducts = true;
		inputBoxTemplate.usePointTemplate = false;
		inputBoxTemplate.pointCoordBar = Unicode.verticalLine;
	}

	/**
	 * OGP string type
	 */
	public static final StringTemplate ogpTemplate = new StringTemplate("ogpTemplate");

	static {
		ogpTemplate.forceSF = false;
		ogpTemplate.internationalizeDigits = false;
		ogpTemplate.setType(StringType.OGP);
		ogpTemplate.localizeCmds = false;
		ogpTemplate.nf = FormatFactory.getPrototype().getNumberFormat(0);
	}

	/**
	 * Default template, just increases precision to max
	 */
	public static final StringTemplate maxPrecision = new StringTemplate("maxPrecision");

	static {
		maxPrecision.sf = FormatFactory.getPrototype().getScientificFormat(15, 20, false);
		maxPrecision.allowMoreDigits = true;
		maxPrecision.forceSF = true;
		maxPrecision.localizeCmds = false;
	}

	/**
	 * GGB-2454
	 */
	public static final StringTemplate screenReaderAscii = new StringTemplate("screenReader");

	static {
		screenReaderAscii.setType(StringType.SCREEN_READER_ASCII);
		screenReaderAscii.localizeCmds = true;
	}

	public static final StringTemplate screenReaderUnicode =
			new StringTemplate("screenReaderUnicode");

	static {
		screenReaderUnicode.setType(StringType.SCREEN_READER_UNICODE);
		screenReaderUnicode.localizeCmds = true;
	}

	/**
	 * High precision, fixed decimal places (15)
	 */
	public static final StringTemplate maxDecimals = new StringTemplate("maxDecimals");

	static {
		maxDecimals.nf = FormatFactory.getPrototype().getNumberFormat(15);
		maxDecimals.allowMoreDigits = false;
		maxDecimals.forceNF = true;
		maxDecimals.localizeCmds = false;
	}

	public static final StringTemplate casCompare = new StringTemplate("casCompare");

	static {
		casCompare.nf = FormatFactory.getPrototype().getNumberFormat(10);
		casCompare.allowMoreDigits = false;
		casCompare.forceNF = true;
		casCompare.localizeCmds = false;
		casCompare.allowShortLhs = false;
	}

	/**
	 * Just used for tests
	 */
	public static final StringTemplate maxPrecision13 = new StringTemplate("maxPrecision13");

	static {
		maxPrecision13.sf = FormatFactory.getPrototype().getScientificFormat(13, 20, false);
		maxPrecision13.allowMoreDigits = true;
		maxPrecision13.forceSF = true;
		maxPrecision13.localizeCmds = false;
		maxPrecision13.printFormPI = "3.141592653590";
	}

	/**
	 * Default template, just increases precision to max 13 not 15 so that when
	 * sent to Giac is treated as a double, not a multi-precision float (MPFR).
	 * #5130
	 */
	public static final StringTemplate giacNumeric13 = new StringTemplate("giacNumeric13");

	static {
		giacNumeric13.sf = FormatFactory.getPrototype().getScientificFormat(13, 20, false);
		giacNumeric13.allowMoreDigits = true;
		giacNumeric13.forceSF = true;
		giacNumeric13.localizeCmds = false;
		giacNumeric13.setType(StringType.GIAC);
		giacNumeric13.allowPiHack = false;
	}

	/**
	 * Default template, just allow bigger precision for Numeric command
	 */
	public static final StringTemplate numericDefault = new StringTemplate("numericDefault");

	static {
		numericDefault.allowMoreDigits = true;
	}

	/**
	 * Not localized template, allow bigger precision for Numeric command
	 */
	public static final StringTemplate numericNoLocal = new StringTemplate("numericNoLocal");

	static {
		numericNoLocal.allowMoreDigits = true;
		numericNoLocal.localizeCmds = false;
		numericNoLocal.forceSF = true;
		numericNoLocal.sf = FormatFactory.getPrototype().getScientificFormat(15, 20, false);
	}

	/**
	 * Default LaTeX template, just allow bigger precision for Numeric command
	 */
	public static final StringTemplate numericLatex = new StringTemplate("numericLatex");

	static {
		numericLatex.setType(StringType.LATEX);
		numericLatex.allowMoreDigits = true;
		numericLatex.allowPiHack = false;
		numericLatex.useRealLabels = true;
	}

	/** Generic template for CAS tests */
	public static final StringTemplate testTemplate = new StringTemplate("testTemplate");

	static {
		testTemplate.internationalizeDigits = false;
		testTemplate.setType(StringType.GEOGEBRA_XML);
		testTemplate.printFormPI = Unicode.PI_STRING;
		// testTemplate.localizeCmds = false;
		testTemplate.sf = FormatFactory.getPrototype().getScientificFormat(15, 20, false);
		testTemplate.changeArcTrig = false;
	}

	/**
	 * No localized digits, max precision
	 */
	public static final StringTemplate testTemplateJSON = new StringTemplate("testTemplate");

	static {
		testTemplateJSON.internationalizeDigits = false;
		// testTemplate.localizeCmds = false;
		testTemplateJSON.sf = FormatFactory.getPrototype().getScientificFormat(15, 20, false);
		testTemplateJSON.changeArcTrig = false;
	}

	/** Template for CAS tests involving Numeric command */
	public static final StringTemplate testNumeric = new StringTemplate("testNumeric");

	static {
		testNumeric.internationalizeDigits = false;
		testNumeric.setType(StringType.GEOGEBRA_XML);
		// testNumeric.localizeCmds = false;
		testNumeric.allowMoreDigits = true;
		testNumeric.sf = FormatFactory.getPrototype().getScientificFormat(15, 20, false);
	}

	/**
	 * Template used for the {@link org.geogebra.common.main.settings.AlgebraStyle#LINEAR_NOTATION}
	 */
	public static final StringTemplate linearNotation = new StringTemplate("linearNotation");

	static {
		linearNotation.setType(StringType.LINEAR_NOTATION);
	}

	/**
	 * Creates default string template
	 *
	 * @param name
	 *            name for debugging
	 */
	protected StringTemplate(String name) {
		internationalizeDigits = true;
		localizeCmds = true;
		setType(StringType.GEOGEBRA);
		this.name = name;
	}

	private static void initForEditing(StringTemplate template) {
		template.sf = FormatFactory.getPrototype()
				.getScientificFormat(GeoElement.MIN_EDITING_PRINT_PRECISION, 20, false);
		template.nf =
				FormatFactory.getPrototype().getNumberFormat(GeoElement.MIN_EDITING_PRINT_PRECISION);
		template.allowMoreDigits = true;
		template.allowCoefficientSimplification = false;
	}

	/**
	 * Returns string type of resulting text
	 *
	 * @return string type
	 */
	public StringType getStringType() {
		return this.stringType;
	}

	/**
	 * Disables international digits, e.g. for CAS and XML
	 *
	 * @return true if we want to allow e.g. arabic digits in output
	 */
	public boolean internationalizeDigits() {
		return this.internationalizeDigits;
	}

	/**
	 *
	 * @return string representation of PI in this template
	 */
	public String getPi() {
		return printFormPI;
	}

	/**
	 *
	 * @return string representation of PI in this template
	 */
	public String getImaginary() {
		return printFormImaginary;
	}

	/**
	 * Creates new string template with given type
	 *
	 * @param t
	 *            string type
	 * @return template
	 */
	public static StringTemplate get(StringType t) {
		if (t == null || t.equals(StringType.GEOGEBRA)) {
			return defaultTemplate;
		}
		StringTemplate tpl = new StringTemplate("TemplateFor:" + t);
		tpl.setType(t);
		return tpl;
	}

	private void setType(StringType t) {
		stringType = t;

		switch (t) {
			case GIAC:
			case LINEAR_NOTATION:
				printFormPI = "pi";
				printFormImaginary = "i";
				break;

			case GEOGEBRA_XML:
				printFormPI = "pi";
				allowPiHack = false;
				printFormImaginary = Unicode.IMAGINARY + "";
				break;

			case LATEX:
				printFormPI = "\\pi ";
				printFormImaginary = "i";
				break;

			case LIBRE_OFFICE:
				printFormPI = "%pi";
				printFormImaginary = "i";
				break;

			case SCREEN_READER_ASCII:
				printFormPI = " pi ";
				printFormImaginary = " i ";
				break;
			case PGF:
			case PSTRICKS:
				allowPiHack = false;
			default:
				// #5129
				// #5130
				printFormPI = Unicode.PI_STRING;
				printFormImaginary = Unicode.IMAGINARY + "";
		}
	}

	/**
	 * Returns whether scientific format (sig digits) should be used (default
	 * templates return the input)
	 *
	 * @param kernelUsesSF
	 *            kernel setting of SF
	 * @return whether scientific format (sig digits) should be used
	 */
	public boolean useScientific(boolean kernelUsesSF) {
		return forceSF || (kernelUsesSF && !forceNF);
	}

	/**
	 * Convenience method instead of getStringType().equals()
	 *
	 * @param t
	 *            string type
	 * @return true if this template uses given type equals
	 */
	public boolean hasType(StringType t) {
		return stringType.equals(t);
	}

	/**
	 * @param type
	 *            string type
	 * @param decimals
	 *            number of decimal places
	 * @param allowMore
	 *            true to use kernel's precision, if it's higher
	 * @return template
	 */
	public static StringTemplate printDecimals(StringType type, int decimals, boolean allowMore) {
		StringTemplate tpl =
				new StringTemplate("TemplateFor:" + type + ",Decimals:" + decimals + "," + allowMore);
		tpl.forceNF = true;
		tpl.allowMoreDigits = allowMore;
		tpl.setType(type);
		tpl.nf = FormatFactory.getPrototype().getNumberFormat(decimals);
		return tpl;
	}

	/**
	 * @param type
	 *            string type
	 * @param decimals
	 *            figures
	 * @param allowMore
	 *            true to use kernel's precision, if it's higher
	 * @return template with given parameters
	 */
	public static StringTemplate printFigures(StringType type, int decimals, boolean allowMore) {
		StringTemplate tpl =
				new StringTemplate("TemplateFor:" + type + ",Figures:" + decimals + "," + allowMore);
		tpl.forceSF = true;
		tpl.allowMoreDigits = allowMore;
		tpl.setType(type);
		tpl.sf = FormatFactory.getPrototype().getScientificFormat(decimals, 20, false);
		return tpl;
	}

	/**
	 * Prints the number to full double precision without using E notation
	 *
	 * @param type
	 *            string type
	 * @return template with given parameters
	 */
	public static StringTemplate fullFigures(StringType type) {
		StringTemplate tpl = new StringTemplate("FullFiguresFor:" + type);
		tpl.forceSF = true;
		tpl.allowMoreDigits = true;
		tpl.setType(type);
		// 308 doesn't seem to work for 1E-300, 350 seems OK
		tpl.sf = FormatFactory.getPrototype().getScientificFormat(16, 350, false);
		return tpl;
	}

	/**
	 * Scientific Notation (eg 2.3 * 4 ^ 5)
	 *
	 * @param type
	 *            string type
	 * @param decimals
	 *            figures
	 * @param allowMore
	 *            true to use kernel's precision, if it's higher
	 * @return template with given parameters
	 */
	public static StringTemplate printScientific(StringType type, int decimals, boolean allowMore) {
		StringTemplate tpl = new StringTemplate(
				"TemplateForScientific:" + type + ",Decimals:" + decimals + "," + allowMore);
		tpl.forceSF = true;
		tpl.allowMoreDigits = allowMore;
		tpl.localizeCmds = false;
		tpl.setType(type);
		tpl.sf = FormatFactory.getPrototype().getScientificFormat(decimals, 20, true);
		return tpl;
	}

	/**
	 * Receives default SF and returns SF to be used
	 *
	 * @param sfk
	 *            default
	 * @return SF to be used
	 */
	public ScientificFormatAdapter getSF(ScientificFormatAdapter sfk) {
		return sf == null || (allowMoreDigits && sfk.getSigDigits() > sf.getSigDigits()) ? sfk : sf;
	}

	/**
	 * Receives default NF and returns NF to be used
	 *
	 * @param nfk
	 *            default
	 * @return NF to be used
	 */
	public NumberFormatAdapter getNF(NumberFormatAdapter nfk) {
		return nf == null
						|| (allowMoreDigits && nfk.getMaximumFractionDigits() > nf.getMaximumFractionDigits())
				? nfk
				: nf;
	}

	/**
	 * Returns whether we need to localize commands
	 *
	 * @return true for localized, false for internal
	 */
	public boolean isPrintLocalizedCommandNames() {
		return localizeCmds;
	}

	/**
	 * Receives default style and returns style that should be actually used
	 *
	 * @param coordStyle
	 *            Kernel.COORD_STYLE_*
	 * @return new style
	 */
	public int getCoordStyle(int coordStyle) {
		return coordStyle;
	}

	/**
	 * @return true if variable prefix should be used
	 */
	public boolean isUseTempVariablePrefix() {
		return usePrefix;
	}

	/**
	 * @return true if more digits than what is set by this template are allowed
	 *         in output
	 */
	public boolean allowMoreDigits() {
		return allowMoreDigits;
	}

	/**
	 * Least positive number not written as 0 with given precision
	 *
	 * @param nf2
	 *            kernel's number format
	 * @return 0.5 * 10^(-number of digits)
	 */
	public double getPrecision(NumberFormatAdapter nf2) {
		int digits = getNF(nf2).getMaximumFractionDigits();
		return digits <= 16 ? precisions[digits] : Math.pow(10, -digits) * .5;
	}

	/**
	 * Objects in macros have two different labels.
	 *
	 * @return whether label within original (true) or current (false)
	 *         construction should be used
	 */
	public boolean isUseRealLabels() {
		return useRealLabels;
	}

	/**
	 * @return copy of this template that prints real labels
	 */
	public StringTemplate deriveReal() {
		StringTemplate copy = copy();
		copy.useRealLabels = true;
		return copy;
	}

	/**
	 * @return copy of this template that simplifies 1*a and -1*a
	 * to a and -a respectively
	 */
	public StringTemplate deriveWithSimplification() {
		StringTemplate copy = copy();
		copy.useSimplifications = true;
		return copy;
	}

	/**
	 * @return Copy of this template that simplifies coefficients as in
	 * {@code deriveWithSimplification} while also omitting zero coefficients.
	 */
	public StringTemplate deriveWithSimplifiedCoefficients() {
		StringTemplate copy = copy();
		copy.useSimplifications = true;
		copy.omitZeroCoefficient = true;
		return copy;
	}

	/**
	 * @return Copy of this template that has coefficient simplification disallowed.
	 */
	public StringTemplate deriveWithoutCoefficientSimplification() {
		StringTemplate copy = copy();
		copy.useSimplifications = false;
		copy.omitZeroCoefficient = false;
		copy.allowCoefficientSimplification = false;
		return copy;
	}

	/**
	 * @return Whether coefficient simplification is allowed.
	 */
	public boolean allowsCoefficientSimplification() {
		return allowCoefficientSimplification;
	}

	private StringTemplate copy() {
		StringTemplate result = new StringTemplate("CopyOf:" + name);
		result.stringType = stringType;
		result.nf = nf;
		result.sf = sf;
		result.usePrefix = usePrefix;
		result.allowMoreDigits = allowMoreDigits;
		result.printFormPI = printFormPI;
		result.printFormImaginary = printFormImaginary;
		result.internationalizeDigits = internationalizeDigits;
		result.useRealLabels = useRealLabels;
		result.localizeCmds = localizeCmds;
		result.forceNF = forceNF;
		result.forceSF = forceSF;
		result.supportsFractions = supportsFractions;
		result.questionMarkForNaN = questionMarkForNaN;
		result.useSimplifications = useSimplifications;
		result.omitZeroCoefficient = omitZeroCoefficient;
		result.allowCoefficientSimplification = allowCoefficientSimplification;
		result.pointCoordBar = pointCoordBar;
		result.allowPiHack = allowPiHack;
		result.displayStyle = displayStyle;
		result.useSurdForFractionalPowers = useSurdForFractionalPowers;
		result.changeArcTrig = changeArcTrig;
		result.numeric = numeric;
		result.niceQuotes = niceQuotes;
		result.printsUnicodeSqrt = printsUnicodeSqrt;
		result.shouldPrintMethodsWithParenthesis = shouldPrintMethodsWithParenthesis;
		result.forEditorParser = forEditorParser;
		result.omitSpaceInCoefficientProducts = omitSpaceInCoefficientProducts;
		result.allowShortLhs = allowShortLhs;
		result.displayEngineeringNotation = displayEngineeringNotation;
		result.usePointTemplate = usePointTemplate;
		result.usePiecewiseTemplate = usePiecewiseTemplate;
		return result;
	}

	@Override
	public String toString() {
		return name;
	}

	/**
	 * Returns the label depending on the current print form. When sending
	 * variables to the underlying CAS, we need to make sure that we don't
	 * overwrite variable names there, so we add the prefix
	 * ExpressionNodeConstants.GGBCAS_VARIABLE_PREFIX.
	 *
	 * @param label
	 *            raw label without prefixes
	 * @return label depending on given string type
	 */
	public String printVariableName(final String label) {
		switch (getStringType()) {
			case GIAC:
				// make sure we don't interfere with reserved names
				// or command names in the underlying CAS
				// see TRAC-793
				return addTempVariablePrefix(label.replace("$", ""));

			case LATEX:
				// eg $1 in "Keep Input" mode
				return label.replace("$", "\\$");

			default:
				// standard case
				return label;
		}
	}

	/**
	 * Returns ExpressionNodeConstants.TMP_VARIABLE_PREFIX + label.
	 *
	 * <p>important eg i -&gt; ggbtmpvari, e -&gt; ggbtmpvare so that they aren't
	 * confused with the constants
	 */
	private static String addTempVariablePrefix(final String label) {

		// keep x, y, z so that x^2+y^2=1 works in Giac
		if (!GeoGebraCAS.needsTmpPrefix(label)) {
			return label;
		}

		StringBuilder sb = new StringBuilder();
		// TMP_VARIABLE_PREFIX + label
		sb.append(Kernel.TMP_VARIABLE_PREFIX);

		// make sure gbtmpvarp' not interpreted as derivative
		// #3607
		sb.append(label.replaceAll("'", "unicode39u"));

		return sb.toString();
	}

	/**
	 * @return copy of this, with string type set to StringType.MATHML
	 */
	public StringTemplate deriveMathMLTemplate() {

		if (stringType.equals(StringType.CONTENT_MATHML)) {
			return this;
		}

		StringTemplate ret = this.copy();

		ret.setType(StringType.CONTENT_MATHML);

		return ret;
	}

	/**
	 * @return copy of this, with string type set to LATEX and more digits allowed
	 */
	public StringTemplate derivePrecisionPreservingLaTeXTemplate() {
		if (stringType.equals(StringType.LATEX) && allowMoreDigits) {
			return this;
		}

		StringTemplate ret = this.copy();
		ret.allowMoreDigits = true;
		ret.setType(StringType.LATEX);

		return ret;
	}

	/**
	 * @return copy of this, with isNumeric() returning true
	 */
	public StringTemplate deriveNumericGiac() {

		if (this.numeric) {
			return this;
		}

		StringTemplate ret = this.copy();

		ret.numeric = true;

		return ret;
	}

	/**
	 * @return whether stringType is for a CAS (ie Giac)
	 */
	public boolean hasCASType() {
		return stringType.isGiac();
	}

	/**
	 * @param v
	 *            expression value
	 * @return whether it's a vector (2D or 3D)
	 */
	protected boolean isNDvector(ExpressionValue v) {
		return v.evaluatesToNonComplex2DVector() || v.evaluatesTo3DVector();
	}

	/**
	 * @return whether line breaks are allowed
	 */
	public boolean isInsertLineBreaks() {
		return false;
	}

	/**
	 * @param l
	 *            left subtree
	 * @param r
	 *            right subtree
	 * @param leftStr
	 *            left subtree as string
	 * @param rightStr
	 *            right subtree as string
	 * @param valueForm
	 *            whether to show values rather than names
	 * @param loc
	 *            localization
	 * @return l+r as string
	 */
	public String plusString(
			ExpressionValue l,
			ExpressionValue r,
			String leftStr,
			String rightStr,
			boolean valueForm,
			Localization loc) {
		StringBuilder sb = new StringBuilder();

		// make sure A:=(1,2) B:=(3,4) A+B works
		// MyVecNode wrapped in ExpressionNode
		ExpressionValue left = l.unwrap();
		ExpressionValue right = r.unwrap();

		final Operation operation = Operation.PLUS;
		switch (stringType) {
			case CONTENT_MATHML:
				MathmlTemplate.mathml(sb, "<plus/>", leftStr, rightStr);
				break;
			case GIAC:
				// don't use isNumberValue(), isListValue as those lead to an
				// evaluate()
				if (left.evaluatesToList()
						&& (right.evaluatesToNumber(false) || right instanceof NumberValue)) {
					// eg {1,2,3} + 10
					sb.append("map(");
					sb.append(leftStr);
					sb.append(",ggx->ggx+(");
					sb.append(rightStr);
					sb.append("))");

					// don't use isNumberValue(), isListValue as those lead to an
					// evaluate()
				} else if ((left.evaluatesToNumber(false) || left instanceof NumberValue)
						&& right.evaluatesToList()) {
					// eg 10 + {1,2,3}
					sb.append("map(");
					sb.append(rightStr);
					sb.append(",ggx->ggx+(");
					sb.append(leftStr);
					sb.append("))");

					// instanceof VectorValue rather than isVectorValue() as
					// ExpressionNode can return true
					// don't use isNumberValue(), isListValue as those lead to an
					// evaluate()
				} else if ((left.evaluatesToNumber(false) || left instanceof NumberValue)
						&& right.evaluatesToNonComplex2DVector()) {

					// Log.debug(leftStr+" "+left.getClass());
					// Log.debug(rightStr+" "+right.getClass());
					// eg 10 + (1,2)
					sb.append("point(real(");
					sb.append(rightStr);
					sb.append("[1])+");
					sb.append(leftStr);
					sb.append(",im(");
					sb.append(rightStr);
					sb.append("[1])+");
					sb.append(leftStr);
					sb.append(')');

					// instanceof VectorValue rather than isVectorValue() as
					// ExpressionNode can return true
				} else if ((right.evaluatesToNumber(false) || right instanceof NumberValue)
						&& left.evaluatesToNonComplex2DVector()) {
					// Log.debug(left.getClass()+" "+right.getClass());
					// eg (1,2) + 10
					sb.append("point(real(");
					sb.append(leftStr);
					sb.append("[1])+");
					sb.append(rightStr);
					sb.append(",im(");
					sb.append(leftStr);
					sb.append("[1])+");
					sb.append(rightStr);
					sb.append(')');

					// don't use isNumberValue() as that leads to an evaluate()
				} else if ((left.evaluatesToNumber(false) || left instanceof NumberValue)
						&& right.evaluatesTo3DVector()) {
					vector3DNumberOperation(rightStr, leftStr, '+', sb);

					// don't use isNumberValue() as that leads to an evaluate()
				} else if (left.evaluatesTo3DVector()
						&& (right.evaluatesToNumber(false) || right instanceof NumberValue)) {
					vector3DNumberOperation(leftStr, rightStr, '+', sb);

				} else if (left.evaluatesToVectorNotPoint() && right.evaluatesToVectorNotPoint()) {

					// Log.debug(left.getClass()+" "+right.getClass());
					// eg vectors (1,2)+(3,4)
					sb.append(leftStr);
					sb.append("+");
					sb.append(rightStr);

				} else if (right instanceof MyVecNDNode && left instanceof MyVecNDNode) {

					MyVecNDNode leftVN = (MyVecNDNode) left;
					MyVecNDNode rightVN = (MyVecNDNode) right;

					// Log.debug(left.getClass()+" "+right.getClass());

					boolean leftIsVector = leftVN.isCASVector();
					boolean rightIsVector = rightVN.isCASVector();

					if (leftIsVector && rightIsVector) {
						// Vector + Vector
						sb.append(leftStr);
						sb.append("+");
						sb.append(rightStr);

					} else if (!leftIsVector && !rightIsVector) {
						// Point + Point
						sb.append("point(");
						sb.append(leftStr);
						sb.append("+");
						sb.append(rightStr);
						sb.append(")");
					} else {
						if (leftVN.getDimension() == 3 || rightVN.getDimension() == 3) {
							sb.append("point(xcoord(");
							sb.append(leftStr);
							sb.append(')');
							sb.append("+xcoord(");
							sb.append(rightStr);
							sb.append("),ycoord(");
							sb.append(leftStr);
							sb.append(")+ycoord(");
							sb.append(rightStr);
							sb.append("),zcoord(");
							sb.append(leftStr);
							sb.append(")+zcoord(");
							sb.append(rightStr);
							sb.append("))");
						} else {
							sb.append("point(");
							sb.append(leftStr);
							sb.append("+");
							sb.append(rightStr);
							sb.append(")");
						}
					}

				} else if (right.evaluatesToNonComplex2DVector() && left.evaluatesToNonComplex2DVector()) {
					// eg f: (x, y) = (3, 2) + t (5, 1)
					sb.append("point(");
					sb.append(leftStr);
					sb.append("+");
					sb.append(rightStr);
					sb.append(')');

				} else if (isNDvector(right) && isNDvector(left)) {

					// eg Evaluate[(1,2,3)+Vector[(10,20,30)]]
					// eg f: (x, y, z) = (3, 2, 1) + t (5, 1, -3)
					sb.append("point(xcoord(");
					sb.append(leftStr);
					sb.append(")+xcoord(");
					sb.append(rightStr);
					sb.append("),ycoord(");
					sb.append(leftStr);
					sb.append(")+ycoord(");
					sb.append(rightStr);
					sb.append("),zcoord(");
					sb.append(leftStr);
					sb.append(")+zcoord(");
					sb.append(rightStr);
					sb.append("))");

				} else {
					// Log.debug("default method" +
					// left.getClass()+" "+right.getClass());

					sb.append('(');
					sb.append(leftStr);
					sb.append(")+(");
					sb.append(rightStr);
					sb.append(')');
				}
				break;

			default:
				// check for 0
				if (valueForm) {
					if (ExpressionNode.isEqualString(left, 0, false)) {
						append(sb, rightStr, right, operation);
						break;
					} else if (ExpressionNode.isEqualString(right, 0, false)) {
						append(sb, leftStr, left, operation);
						break;
					}
				}
				if (handleZeroOperand(sb, leftStr, left, rightStr, right, true)) {
					break;
				}
				int leftop = ExpressionNode.opID(left);
				if (left instanceof Equation
						|| (leftop >= 0 && leftop < Operation.PLUS.ordinal())
						|| endsWithSumOrProduct(left, valueForm)) {
					appendWithBrackets(sb, leftStr, loc);
				} else {
					sb.append(leftStr);
				}

				// we need parentheses around right text
				// if right is not a leaf expression or
				// it is a leaf GeoElement without a label (i.e. it is
				// calculated somehow)
				if (left.evaluatesToText()
						&& (!right.isLeaf() || (right.isGeoElement() && !((GeoElement) right).isLabelSet()))) {
					if (stringType.equals(StringType.LATEX) && isInsertLineBreaks()) {
						sb.append(" \\-+ ");
					} else {
						getPlus(sb, loc);
					}
					appendWithBrackets(sb, rightStr, loc);
				} else {
					// convert + - to -
					if (rightStr.charAt(0) == '-' || rightStr.charAt(0) == Unicode.MINUS) {
						if (stringType.equals(StringType.LATEX) && isInsertLineBreaks()) {
							sb.append(" \\-- ");
						} else {
							getMinus(sb, loc);
						}
						sb.append(rightStr.substring(1));
					} else if (rightStr.startsWith(Unicode.RIGHT_TO_LEFT_UNARY_MINUS_SIGN)) { // Arabic
						// convert
						// +
						// -
						// to
						// -
						if (stringType.equals(StringType.LATEX) && isInsertLineBreaks()) {
							sb.append(" \\-- ");
						} else {
							getMinus(sb, loc);
						}
						append(sb, rightStr.substring(3), right, Operation.PLUS);
					} else {
						if (stringType.equals(StringType.LATEX) && isInsertLineBreaks()) {
							sb.append(" \\-+ ");
						} else {
							getPlus(sb, loc);
						}
						append(sb, rightStr, right, Operation.PLUS);
					}
				}
				break;
		}
		return sb.toString();
	}

	private void vector3DNumberOperation(
			String vectorStr, String numberStr, char operation, StringBuilder sb) {
		sb.append("(xcoord(");
		sb.append(vectorStr);
		sb.append(")").append(operation);
		sb.append(numberStr);
		sb.append(",ycoord(");
		sb.append(vectorStr);
		sb.append(")").append(operation);
		sb.append(numberStr);
		sb.append(",zcoord(");
		sb.append(vectorStr);
		sb.append(")").append(operation);
		sb.append(numberStr);
		sb.append(')');
	}

	/**
	 * @param leftStr Left subtree as string
	 * @param rightStr Right subtree as string
	 * @return leftStr + rightStr
	 */
	public String invisiblePlusString(String leftStr, String rightStr) {
		if (stringType == StringType.GIAC) {
			return leftStr + "+" + rightStr;
		}
		return leftStr + Unicode.INVISIBLE_PLUS + rightStr;
	}

	/**
	 * Appends localized + to a StringBUilder
	 * @param sb builder
	 * @param loc localization
	 */
	public void getPlus(StringBuilder sb, Localization loc) {
		if (stringType == StringType.SCREEN_READER_ASCII) {
			sb.append(ScreenReader.getPlus(loc));
		} else {
			appendOptionalSpace(sb);
			sb.append('+');
			appendOptionalSpace(sb);
		}
	}

	/**
	 * Appends localized - to a StringBUilder
	 * @param sb builder
	 * @param loc localization
	 */
	public void getMinus(StringBuilder sb, Localization loc) {
		if (stringType == StringType.SCREEN_READER_ASCII) {
			sb.append(ScreenReader.getMinus(loc));
		} else if (stringType == StringType.SCREEN_READER_UNICODE) {
			sb.append(" ").append(Unicode.MINUS).append(" ");
		} else {
			appendOptionalSpace(sb);
			sb.append("-");
			appendOptionalSpace(sb);
		}
	}

	/**
	 * @return ( or \left(
	 */
	public String leftBracket(Localization loc) {
		if (stringType == StringType.SCREEN_READER_ASCII) {
			return ScreenReader.getOpenParenthesis(loc);
		}
		return left() + "(";
	}

	/**
	 * @return ) or \right)
	 */
	public String rightBracket(Localization loc) {
		if (stringType == StringType.SCREEN_READER_ASCII) {
			return ScreenReader.getCloseParenthesis(loc);
		}
		return right() + ")";
	}

	/**
	 * @return [ or \left[
	 */
	public String leftSquareBracket() {
		return left() + "[";
	}

	/**
	 * @return ] or \right]
	 */
	public String rightSquareBracket() {
		return right() + "]";
	}

	/**
	 * @return semicolon
	 */
	public String polarSeparator(Localization loc) {
		if (stringType.equals(StringType.SCREEN_READER_ASCII)) {
			return ScreenReader.getSemicolon(loc);
		}

		return ";";
	}

	private String right() {
		if (stringType.equals(StringType.LATEX)) {
			return " \\right";
		} else if (stringType.equals(StringType.LIBRE_OFFICE)) {
			return " right ";
		} else {
			return "";
		}
	}

	private String left() {
		if (stringType.equals(StringType.LATEX)) {
			return "\\left";
		} else if (stringType.equals(StringType.LIBRE_OFFICE)) {
			return " left ";
		} else {
			return "";
		}
	}

	/**
	 * @param l
	 *            left expression
	 * @param r
	 *            right expression
	 * @param leftStr
	 *            serialized left expression
	 * @param rightStr
	 *            serialized right expression
	 * @param valueForm
	 *            whether to substitute variables
	 * @param loc
	 *            localization
	 * @return l-r with appropriate brackets
	 */
	public String minusString(
			ExpressionValue l,
			ExpressionValue r,
			String leftStr,
			String rightStr,
			boolean valueForm,
			Localization loc) {
		// make sure A:=(1,2) B:=(3,4) A-B works
		// MyVecNode wrapped in ExpressionNode
		ExpressionValue left = l.unwrap();
		ExpressionValue right = r.unwrap();

		StringBuilder sb = new StringBuilder();
		switch (stringType) {
			case CONTENT_MATHML:
				MathmlTemplate.mathml(sb, "<minus/>", leftStr, rightStr);
				break;
			case GIAC:
				if (left.evaluatesToList()
						&& (right.evaluatesToNumber(false) || right instanceof NumberValue)) {
					// eg {1,2,3} + 10
					sb.append("map(");
					sb.append(leftStr);
					sb.append(",ggx->ggx-(");
					sb.append(rightStr);
					sb.append("))");

				} else if ((left.evaluatesToNumber(false) || left instanceof NumberValue)
						&& right.evaluatesToList()) {
					// eg 10 + {1,2,3}
					sb.append("map(");
					sb.append(rightStr);
					sb.append(",ggx->");
					sb.append(leftStr);
					sb.append("-ggx)");

				} else if ((left.evaluatesToNumber(false) || left instanceof NumberValue)
						&& right.evaluatesToNonComplex2DVector()) {
					// eg 10 - (1,2)
					sb.append("point(");
					sb.append(leftStr);
					sb.append("-real(");
					sb.append(rightStr);
					sb.append("[1])");
					sb.append(",");
					sb.append(leftStr);
					sb.append("-im(");
					sb.append(rightStr);
					sb.append("[1]))");

				} else if ((right.evaluatesToNumber(false) || right instanceof NumberValue)
						&& left.evaluatesToNonComplex2DVector()) {
					// eg (1,2) - 10
					sb.append("point(real(");
					sb.append(leftStr);
					sb.append("[1])-(");
					sb.append(rightStr);
					sb.append("),im(");
					sb.append(leftStr);
					sb.append("[1])-(");
					sb.append(rightStr);
					sb.append("))");

				} else if ((left.evaluatesToNumber(false) || left instanceof NumberValue)
						&& right.evaluatesTo3DVector()) {
					// eg 10 - (1,2,3)
					vector3DNumberOperation(rightStr, leftStr, '-', sb);

					// don't use isNumberValue(), isListValue as those lead to an
					// evaluate()
				} else if (left.evaluatesTo3DVector()
						&& (right.evaluatesToNumber(false) || right instanceof NumberValue)) {
					// eg (1,2,3) - 10
					vector3DNumberOperation(leftStr, rightStr, '-', sb);

				} else if (left.evaluatesToVectorNotPoint() && right.evaluatesToVectorNotPoint()) {
					// Log.debug(left.getClass()+" "+right.getClass());
					// eg Vectors (1,2)-(3,4)
					sb.append('(');
					sb.append(leftStr);
					sb.append("-(");
					sb.append(rightStr);
					sb.append("))");

				} else if (right instanceof MyVecNDNode && left instanceof MyVecNDNode) {

					MyVecNDNode leftVN = (MyVecNDNode) left;
					MyVecNDNode rightVN = (MyVecNDNode) right;

					// Log.debug(left.getClass()+" "+right.getClass());

					boolean leftIsVector = leftVN.isCASVector();
					boolean rightIsVector = rightVN.isCASVector();

					if (leftIsVector && rightIsVector) {
						// Vector - Vector
						sb.append('(');
						sb.append(leftStr);
						sb.append("-(");
						sb.append(rightStr);
						sb.append("))");

					} else if (!leftIsVector && !rightIsVector) {
						// Point + Point
						sb.append("point(");
						sb.append(leftStr);
						sb.append("-");
						sb.append(rightStr);
						sb.append(")");
					} else {
						if (leftVN.getDimension() == 3 || rightVN.getDimension() == 3) {
							sb.append("point(xcoord(");
							sb.append(leftStr);
							sb.append(")-xcoord(");
							sb.append(rightStr);
							sb.append("),ycoord(");
							sb.append(leftStr);
							sb.append(")-ycoord(");
							sb.append(rightStr);
							sb.append("),zcoord(");
							sb.append(leftStr);
							sb.append(")-zcoord(");
							sb.append(rightStr);
							sb.append("))");
						} else {
							sb.append("point(");
							sb.append(leftStr);
							sb.append("-");
							sb.append(rightStr);
							sb.append(")");
						}
					}

				} else if (right.evaluatesToNonComplex2DVector() && left.evaluatesToNonComplex2DVector()) {
					// eg f: (x, y) = (3, 2) - t (5, 1)
					sb.append("point(");
					sb.append(leftStr);
					sb.append("-");
					sb.append(rightStr);
					sb.append(')');

				} else if (isNDvector(right) && isNDvector(left)) {
					// Log.debug(left.getClass()+" "+right.getClass());
					// eg (1,2)-(3,4)
					// eg f: (x, y, z) = (3, 2, 1) - t (5, 1, -3)
					sb.append("point(xcoord(");
					sb.append(leftStr);
					sb.append(")-xcoord(");
					sb.append(rightStr);
					sb.append("),ycoord(");
					sb.append(leftStr);
					sb.append(")-ycoord(");
					sb.append(rightStr);
					sb.append("),zcoord(");
					sb.append(leftStr);
					sb.append(")-zcoord(");
					sb.append(rightStr);
					sb.append("))");
				} else {

					sb.append('(');
					sb.append(leftStr);
					sb.append(")-(");
					sb.append(rightStr);
					sb.append(')');
				}
				break;

			default:
				if (handleZeroOperand(sb, leftStr, left, rightStr, right, false)) {
					break;
				}
				if (left instanceof Equation || endsWithSumOrProduct(left, valueForm)) {
					appendWithBrackets(sb, leftStr, loc);
				} else {
					append(sb, leftStr, left, Operation.PLUS);
				}

				if (!requiresBrackets(right, valueForm)) { // not +, -
					if (rightStr.charAt(0) == '-') { // convert - - to +
						if (stringType.equals(StringType.LATEX) && isInsertLineBreaks()) {
							sb.append(" \\-+ ");
						} else {
							getPlus(sb, loc);
						}
						sb.append(rightStr.substring(1));
					} else if (rightStr.startsWith(Unicode.RIGHT_TO_LEFT_UNARY_MINUS_SIGN)) { // Arabic
						// convert -- to +
						if (stringType.equals(StringType.LATEX) && isInsertLineBreaks()) {
							sb.append(" \\-+ ");
						} else {
							getPlus(sb, loc);
						}
						sb.append(rightStr.substring(3));
					} else {
						if (stringType.equals(StringType.LATEX) && isInsertLineBreaks()) {
							sb.append(" \\-- ");
						} else {
							getMinus(sb, loc);
						}
						sb.append(rightStr);
					}
				} else {
					// fix for changing height in Algebra View plus / minus
					if (stringType.equals(StringType.LATEX) && isInsertLineBreaks()) {
						sb.append(" \\-- ");
					} else {
						getMinus(sb, loc);
					}
					appendWithBrackets(sb, rightStr, loc);
				}
				break;
		}
		return sb.toString();
	}

	private boolean requiresBrackets(ExpressionValue value, boolean valueForm) {
		if (value.isLeaf()) {
			if (!valueForm) {
				return false;
			}

			if (value instanceof FunctionalNVar
					&& ((FunctionalNVar) value).getFunctionExpression() != null) {
				ExpressionValue fun = ((FunctionalNVar) value).getFunctionExpression().unwrap();
				int opId = ExpressionNode.opID(fun);
				return opId != -1 && opId < Operation.MULTIPLY.ordinal();
			}

			return false;
		}

		if (value.isOperation(Operation.FUNCTION)) {
			return requiresBrackets(value.wrap().getLeft(), valueForm);
		}

		if (ExpressionNode.opID(value.unwrap()) == Operation.MULTIPLY.ordinal()) {
			return isVectorMatrixMultiplication(value);
		}

		return ExpressionNode.opID(value.unwrap()) < Operation.MULTIPLY.ordinal();
	}

	/**
	 * Multiplying a vector with another vector or a vector with a matrix should
	 * append brackets left and right
	 * @param value ExpressionValue
	 * @return True if this is a vector * vector or vector * matrix multiplication, false else
	 */
	private boolean isVectorMatrixMultiplication(ExpressionValue value) {
		ExpressionValue left = value.wrap().getLeft();
		ExpressionValue right = value.wrap().getRight();
		if (left != null && right != null) {
			return ((left.evaluatesToList() || isNDvector(left)) && isNDvector(right))
					|| (isNDvector(left) && (right.evaluatesToList() || isNDvector(right)));
		}
		return false;
	}

	/**
	 * @param left
	 *            left expression
	 * @param right
	 *            right expression
	 * @param leftStr
	 *            serialized left expression
	 * @param rightStr
	 *            serialized right expression
	 * @param valueForm
	 *            whether to substitute variables
	 * @param loc
	 *            localization
	 * @return left + right with appropriate brackets
	 */
	@SuppressWarnings("PMD.AvoidDeeplyNestedIfStmts")
	public String multiplyString(
			ExpressionValue left,
			ExpressionValue right,
			String leftStr,
			String rightStr,
			boolean valueForm,
			Localization loc) {
		StringBuilder sb = new StringBuilder();
		switch (stringType) {
			case CONTENT_MATHML:
				MathmlTemplate.mathml(sb, "<times/>", leftStr, rightStr);
				break;
			case GIAC:
				appendGiacMultiplication(sb, left, right, leftStr, rightStr, valueForm);
				break;
			default:
				appendMultiplySpecial(sb, leftStr, rightStr, left, loc);
				if (sb.length() > 0) {
					break;
				}

			case LATEX:
			case LIBRE_OFFICE:
				if (!Unicode.DEGREE_STRING.equals(rightStr)
						&& !RAD.equals(rightStr)
						&& handleSpecialMultiplier(sb, leftStr, rightStr, left, right)) {
					break;
				}

				boolean nounary = true;

				// vector * (matrix * vector) needs brackets; always use brackets
				// for internal templates
				if (useExtensiveBrackets()) {
					sb.append(leftBracket(loc));
				}

				// left wing
				if (!requiresBrackets(left, valueForm) && !endsWithSumOrProduct(left, valueForm)) {
					if (left instanceof MinusOne) { // unary minus
						nounary = false;
						sb.append('-');
					} else {
						if (leftStr.startsWith(Unicode.RIGHT_TO_LEFT_UNARY_MINUS_SIGN)) {
							// brackets needed for eg Arabic digits
							sb.append(Unicode.RIGHT_TO_LEFT_MARK);
							appendWithBrackets(sb, leftStr, loc);
							sb.append(Unicode.RIGHT_TO_LEFT_MARK);
						} else {
							sb.append(leftStr);
						}
					}
				} else {
					appendWithBrackets(sb, leftStr, loc);
				}

				// right wing
				int opIDRight = ExpressionNode.opID(right);
				if (opIDRight == Operation.DIVIDE.ordinal() && !nounary && stringType == StringType.LATEX) {
					sb.append(rightStr);
				} else if (!requiresBrackets(right, valueForm)) {
					boolean showMultiplicationSign = false;
					boolean multiplicationSpaceNeeded = true;
					if (nounary) {
						switch (stringType) {
							case PGF:
							case PSTRICKS:
							case GEOGEBRA_XML:
							case GIAC:
							case SCREEN_READER_ASCII:
							case LINEAR_NOTATION:
								showMultiplicationSign = true;
								break;

							case LIBRE_OFFICE:
							case LATEX:
								// check if we need a multiplication sign, see #414
								// digit-digit, e.g. 3 * 5
								// digit-fraction, e.g. 3 * \frac{5}{2}
								if (!leftStr.isEmpty() && !rightStr.isEmpty()) {
									char lastLeft = leftStr.charAt(leftStr.length() - 1);
									char firstRight = rightStr.charAt(0);
									showMultiplicationSign = StringUtil.isDigit(firstRight)
											// left is digit or ends with }, e.g. exponent,
											// fraction
											|| (StringUtil.isDigit(lastLeft) || lastLeft == '}')
													&& rightStr.startsWith("\\frac");
									boolean leftEndsInNumber = endsInNumberForProductSpacing(left, valueForm)
											|| (omitSpaceInCoefficientProducts && requiresBrackets(left, valueForm));
									multiplicationSpaceNeeded = !isDegree(right)
											&& (!leftEndsInNumber
													|| !omitSpaceInCoefficientProducts
													|| isFunctionCall(right));
								}
								break;

							default: // GeoGebra syntax
								if (!leftStr.isEmpty() && !rightStr.isEmpty()) {
									char lastLeft = leftStr.charAt(leftStr.length() - 1);
									char firstRight = rightStr.charAt(0);
									// check if we need a multiplication sign, see #414
									// digit-digit, e.g. 3 * 5
									showMultiplicationSign = (Character.isDigit(lastLeft) || lastLeft == ')')
													&& (StringUtil.isDigit(firstRight)
															// 3*E23AB can't be written 3E23AB
															|| (firstRight == 'E'))
											|| StringUtil.isDigit(firstRight)
											|| (isForEditorParser() && right.isOperation(Operation.DIVIDE));
									// check if we need a multiplication space:
									multiplicationSpaceNeeded = showMultiplicationSign;
									if (!multiplicationSpaceNeeded) {
										// check if we need a multiplication space:
										// it's needed except for number * character,
										// e.g. 23x
										// need to check start and end for eg A1 * A2
										boolean leftEndsInNumber = endsInNumberForProductSpacing(left, valueForm)
												|| (omitSpaceInCoefficientProducts && requiresBrackets(left, valueForm));

										// check if we need a multiplication space:
										// all cases except number * character, e.g. 3x
										// pi*x DOES need a multiply
										multiplicationSpaceNeeded = !leftEndsInNumber
												|| Character.isDigit(firstRight)
												|| rightStr.equals(RAD)
												|| (forEditorParser
														&& (!omitSpaceInCoefficientProducts || isFunctionCall(right)));
									}
								}
						}

						if (stringType.equals(StringType.LATEX) && isInsertLineBreaks()) {
							sb.append("\\-");
						}

						if (showMultiplicationSign
								|| (multiplicationSpaceNeeded && omitSpaceInCoefficientProducts)) {
							sb.append(multiplicationSign(loc));
						} else if (multiplicationSpaceNeeded) {
							// space instead of multiplication sign
							sb.append(multiplicationSpace());
						}
					}

					boolean rtlMinus;
					// show parentheses around these cases
					if ((rtlMinus = rightStr.startsWith(Unicode.RIGHT_TO_LEFT_UNARY_MINUS_SIGN))
							|| (!rightStr.isEmpty() && (rightStr.charAt(0) == '-')) // 2 (-5) or -(-5)
							|| (!nounary
									&& !right.isLeaf() // -(x*a) or -(x/a)
									&& (opIDRight <= Operation.DIVIDE.ordinal()))) {
						if (rtlMinus) {
							sb.append(Unicode.RIGHT_TO_LEFT_MARK);
						}
						appendWithBrackets(sb, rightStr, loc);
						if (rtlMinus) {
							sb.append(Unicode.RIGHT_TO_LEFT_MARK);
						}
					} else {
						// -1.0 * 5 becomes "-5"
						sb.append(rightStr);
					}
				} else { // right is + or - tree
					if (nounary) {
						switch (stringType) {
							case PGF:
							case PSTRICKS:
							case GEOGEBRA_XML:
							case GIAC:
							case SCREEN_READER_ASCII:
							case LINEAR_NOTATION:
								sb.append(multiplicationSign(loc));
								break;

							default:
								if (!omitSpaceInCoefficientProducts
										|| !canOmitSpaceBeforeBracket(left, valueForm)) {
									// space instead of multiplication sign
									sb.append(multiplicationSpace());
								}
						}
					}
					appendWithBrackets(sb, rightStr, loc);
				}

				// vector * (matrix * vector) needs brackets; always use brackets
				// for internal templates
				if (useExtensiveBrackets()) {
					sb.append(rightBracket(loc));
				}

				break;
		}
		return sb.toString();
	}

	private boolean isDegree(ExpressionValue right) {
		return right instanceof MySpecialDouble
				&& Unicode.DEGREE_STRING.equals(right.toString(defaultTemplate));
	}

	/**
	 * Whether the space before a bracketed factor (eg "(x-2)" in "3(x-1)(x-2)") can be
	 * omitted, based on the factor immediately to its left being numeric or already bracketed.
	 */
	private boolean canOmitSpaceBeforeBracket(ExpressionValue left, boolean valueForm) {
		ExpressionValue lastFactor = left;
		if (left.isOperation(Operation.MULTIPLY) || left.isOperation(Operation.MULTIPLY_OR_FUNCTION)) {
			lastFactor = left.wrap().getRight();
		}
		if (lastFactor.isOperation(Operation.POWER)) {
			return false;
		}
		return isNumericFactor(lastFactor, valueForm) || requiresBrackets(lastFactor, valueForm);
	}

	private boolean isNumericFactor(ExpressionValue value, boolean valueForm) {
		if (value.isOperation(Operation.POWER)) {
			ExpressionNode power = value.wrap();
			return endsInNumberForProductSpacing(power.getLeft(), valueForm)
					&& endsInNumberForProductSpacing(power.getRight(), valueForm);
		}
		return endsInNumberForProductSpacing(value, valueForm);
	}

	private static boolean isFunctionCall(ExpressionValue right) {
		Operation operation = right.wrap().getOperation();
		return operation == Operation.FUNCTION
				|| operation == Operation.FUNCTION_NVAR
				|| (Operation.isSimpleFunction(operation) && operation != Operation.FACTORIAL);
	}

	private boolean endsInNumberForProductSpacing(ExpressionValue value, boolean valueForm) {
		if (omitSpaceInCoefficientProducts
				&& value instanceof MySpecialDouble
				&& StringUtil.isNumber(value.toString(StringTemplate.defaultTemplate))) {
			return true;
		}
		return value.wrap().endsInNumber(valueForm);
	}

	private void appendGiacMultiplication(
			StringBuilder sb,
			ExpressionValue left,
			ExpressionValue right,
			String leftStr,
			String rightStr,
			boolean valueForm) {
		if (right instanceof ExpressionNode
				&& ((ExpressionNode) right).getOperation().isInequality()
				&& left.evaluatesToNumber(false)) {
			// eg 3(x<4)
			// MySpecialDouble shouldn't be negative, but just in case:
			boolean reverse = left.evaluateDouble() < 0;

			sb.append('(');
			sb.append(leftStr);
			sb.append(")*(");
			sb.append(expToString(((ExpressionNode) right).getLeft(), valueForm));
			sb.append(')');
			sb.append(op((ExpressionNode) right, reverse));
			sb.append('(');
			sb.append(leftStr);
			sb.append(")*(");
			sb.append(expToString(((ExpressionNode) right).getRight(), valueForm));
			sb.append(')');
		} else if (left instanceof ExpressionNode
				&& ((ExpressionNode) left).getOperation().isInequality()
				&& right.evaluatesToNumber(false)) {
			// eg 3(x<4)
			// MySpecialDouble shouldn't be negative, but just in case:
			boolean reverse = right.evaluateDouble() < 0;

			sb.append('(');
			sb.append(rightStr);
			sb.append(")*(");
			sb.append(expToString(((ExpressionNode) left).getLeft(), valueForm));
			sb.append(')');
			sb.append(op((ExpressionNode) left, reverse));
			sb.append('(');
			sb.append(rightStr);
			sb.append(")*(");
			sb.append(expToString(((ExpressionNode) left).getRight(), valueForm));
			sb.append(')');
		} else if (ExpressionNode.isEqualString(left, -1, !valueForm)) {
			sb.append("-(");
			sb.append(rightStr);
			sb.append(')');
		} else {
			sb.append("(");
			sb.append(leftStr);
			sb.append(")*(");
			sb.append(rightStr);
			sb.append(")");
		}
	}

	private void appendMultiplySpecial(
			StringBuilder sb, String leftStr, String rightStr, ExpressionValue left, Localization loc) {
		// no check for 0: we need 0x + 1 to be a function, not number

		// check for degree sign or 1degree or degree1 (eg for Arabic)
		if ((rightStr.length() == 2
						&& ((rightStr.charAt(0) == Unicode.DEGREE_CHAR
										&& rightStr.charAt(1) == (loc.getZero() + 1))
								|| (rightStr.charAt(1) == Unicode.DEGREE_CHAR
										&& rightStr.charAt(0) == loc.getZero() + 1)))
				|| rightStr.equals(getDegree())) {

			boolean isMinusOnRight = loc.isMinusOnRight(this);
			String degSymbol = "1".equals(leftStr) ? getDegree() : getDegrees();
			if (isMinusOnRight) {
				sb.append(degSymbol);
			}

			if (!left.isLeaf()) {
				sb.append('('); // needed for eg (a+b)\u00b0
			}
			sb.append(leftStr);
			if (!left.isLeaf()) {
				sb.append(')'); // needed for eg (a+b)\u00b0
			}

			if (!isMinusOnRight) {
				sb.append(degSymbol);
			}
		}
	}

	/**
	 * In case {@code useSimplifications} is {@code true} we want to get rid of 1 and -1 as
	 * coefficients. In case {@code omitZeroCoefficient} is {@code true} we want to omit the
	 * zero coefficient.
	 * @param sb StringBuilder
	 * @param leftStr LHS of multiplication
	 * @param rightStr RHS of multiplication
	 * @param left Left ExpressionValue
	 * @param right Right ExpressionValue
	 * @return Whether the multiplication was simplified.
	 */
	private boolean handleSpecialMultiplier(
			StringBuilder sb,
			String leftStr,
			String rightStr,
			ExpressionValue left,
			ExpressionValue right) {
		if (useSimplifications) {
			if ("1".equals(leftStr)) {
				append(sb, rightStr, right, Operation.MULTIPLY);
				return true;
			}
			if ("-1".equals(leftStr)) {
				if (right.isExpressionNode()
						&& right.wrap().getOperation() == Operation.MULTIPLY
						&& right.wrap().getLeft().evaluateDouble() == -1
						&& rightStr.startsWith("-")) {
					sb.append(rightStr.substring(1));
				} else {
					sb.append("-");
					append(sb, rightStr, right, Operation.MULTIPLY);
				}
				return true;
			}
		}
		if (omitZeroCoefficient
				&& ("0".equals(leftStr) || "-0".equals(leftStr))
				&& DoubleUtil.isZero(left.evaluateDouble(), Kernel.MAX_DOUBLE_PRECISION)
				&& isPolynomialExpression(right)) {
			sb.append("0");
			return true;
		}
		return false;
	}

	/**
	 * Returns whether an expression consists only of polynomial-compatible operations.
	 * @param ev ExpressionValue to check
	 * @return whether {@code ev} is a polynomial expression
	 */
	private static boolean isPolynomialExpression(ExpressionValue ev) {
		if (ev == null || ev.isConstant() || !ev.isExpressionNode()) {
			return true;
		}
		ExpressionNode node = ev.wrap();
		return switch (node.getOperation()) {
			case PLUS, MINUS, MULTIPLY ->
				isPolynomialExpression(node.getLeft()) && isPolynomialExpression(node.getRight());
			case DIVIDE, POWER ->
				isPolynomialExpression(node.getLeft()) && node.getRight().isConstant();
			default -> false;
		};
	}

	/**
	 * When {@code omitZeroCoefficient} is {@code true}, handles the case where one
	 * operand of an addition or subtraction is zero.
	 * @param sb StringBuilder
	 * @param leftStr LHS of addition/subtraction
	 * @param left Left ExpressionValue
	 * @param rightStr RHS of addition/subtraction
	 * @param right Right ExpressionValue
	 * @param isAddition {@code true} for PLUS, {@code false} for MINUS
	 * @return true if one operand was zero and the content was added to the StringBuilder
	 */
	private boolean handleZeroOperand(
			StringBuilder sb,
			String leftStr,
			ExpressionValue left,
			String rightStr,
			ExpressionValue right,
			boolean isAddition) {
		if (!omitZeroCoefficient) {
			return false;
		}

		if (isZeroOrEmptyString(leftStr)) {
			if (!isZeroOrEmptyString(rightStr)) {
				if (isAddition) {
					append(sb, rightStr, right, Operation.PLUS);
				} else {
					sb.append("-");
					append(sb, rightStr, right, Operation.PLUS);
				}
				return true;
			}
		}

		if (isZeroOrEmptyString(rightStr)) {
			append(sb, leftStr, left, Operation.PLUS);
			return true;
		}

		return false;
	}

	private boolean isZeroOrEmptyString(String str) {
		return "0".equals(str) || "-0".equals(str) || str.isEmpty();
	}

	/**
	 * To be safe add more brackets for XML, giac, PSTRICKS, ... but not to
	 * human readable formats (localized or GGB syntax in scientific calculator)
	 *
	 * @return whether to add extra brackets around multiplication
	 */
	private boolean useExtensiveBrackets() {
		return !localizeCmds && stringType != StringType.GEOGEBRA && stringType != StringType.LATEX;
	}

	/**
	 * @param v
	 *            expression
	 * @param valueMode
	 *            whether to print value rather than definition
	 * @return serialized expression
	 */
	protected String expToString(ExpressionValue v, boolean valueMode) {
		return valueMode ? v.toValueString(this) : v.toString(this);
	}

	private static String op(ExpressionNode right, boolean reverse) {

		switch (right.getOperation()) {
			case LESS:
				return reverse ? ">" : "<";
			case LESS_EQUAL:
				return reverse ? ">=" : "<=";
			case GREATER_EQUAL:
				return reverse ? "<=" : ">=";
			case GREATER:
				return reverse ? "<" : ">";
		}

		return null;
	}

	/**
	 * @param loc
	 *            localization
	 * @return multiplication sign
	 */
	protected String multiplicationSign(Localization loc) {
		switch (stringType) {
			case LATEX:
				return " \\cdot ";

			case LIBRE_OFFICE:
				return " cdot ";

			case GEOGEBRA:
				// space for multiplication
				return !forEditorParser ? " * " : "*";

			case SCREEN_READER_ASCII:
				return ScreenReader.getTimes(loc);

			default:
				return " * ";
		}
	}

	/**
	 * Appends space to string builder if needed (for operators)
	 * @param sb string builder
	 */
	public void appendOptionalSpace(StringBuilder sb) {
		if (!forEditorParser) {
			sb.append(" ");
		}
	}

	/**
	 * @return space if needed (for operators), or empty string for editor parser
	 */
	public String getOptionalSpace() {
		return !forEditorParser ? " " : "";
	}

	/**
	 * @return space denoting multiplication
	 */
	public String multiplicationSpace() {
		// wide space for multiplication space in LaTeX
		return stringType.equals(StringType.LATEX) ? " " + LATEX_THICK_SPACE + " " : " ";
	}

	/**
	 * Append expression to the string builder, add brackets if needed. Special
	 * handling for symbolic fractions.
	 *
	 * @param sb
	 *            builder
	 * @param str
	 *            serialized expression
	 * @param ev
	 *            expression
	 * @param op
	 *            parent node operation
	 */
	public void append(StringBuilder sb, String str, ExpressionValue ev, Operation op) {
		if (isFraction(ev)) {
			append(sb, str, ((GeoElement) ev).getDefinition(), op);
			return;
		}
		if (ev.isLeaf()
				|| (ExpressionNode.opID(ev) >= op.ordinal())
						&& (!ExpressionNode.chainedBooleanOp(op)
								|| !ExpressionNode.chainedBooleanOp(ev.wrap().getOperation()))) {
			sb.append(str);
		} else {
			appendWithBrackets(sb, str, ev.getLocalization());
		}
	}

	/**
	 * @param ev
	 *            expression
	 * @return whether expression is a GeoNumeric that needs to be written as a
	 *         fraction
	 */
	public static boolean isFraction(ExpressionValue ev) {
		return ev.isGeoElement()
				&& ((GeoElement) ev).isGeoNumeric()
				&& ((GeoNumeric) ev).isSymbolicMode()
				&& ((GeoElement) ev).getDefinition() != null
				&& ((GeoElement) ev).getDefinition().isFraction();
	}

	/**
	 * @param left
	 *            left expression
	 * @param right
	 *            right expression
	 * @param leftStr
	 *            serialized left expression
	 * @param rightStr
	 *            serialized right expression
	 * @param valueForm
	 *            whether to substitute variables
	 * @param loc
	 *            localization
	 * @return left / right with appropriate brackets
	 */
	public String divideString(
			ExpressionValue left,
			ExpressionValue right,
			String leftStr,
			String rightStr,
			boolean valueForm,
			Localization loc) {
		StringBuilder sb = new StringBuilder();
		switch (stringType) {
			case SCREEN_READER_ASCII:
				ScreenReader.fraction(sb, leftStr, rightStr, loc);

				break;
			case CONTENT_MATHML:
				MathmlTemplate.mathml(sb, "<divide/>", leftStr, rightStr);
				break;
			case LATEX:
				sb.append("\\frac{");
				sb.append(leftStr);
				sb.append("}{");
				sb.append(rightStr);
				sb.append("}");
				break;
			case LIBRE_OFFICE:
				sb.append("{ ");
				sb.append(leftStr);
				sb.append(" } over { ");
				sb.append(rightStr);
				sb.append(" }");
				break;

			case GIAC:
				sb.append("(");
				sb.append(leftStr);
				sb.append(")/(");
				sb.append(rightStr);
				sb.append(')');
				break;

			default:
				if (forEditorParser) {
					appendWithBrackets(sb, leftStr, loc);
					sb.append('/');
					appendWithBrackets(sb, rightStr, loc);
					break;
				}

				// left wing
				// put parentheses around +, -, *
				if (left.isExpressionNode()
						&& ((ExpressionNode) left).getOperation() == Operation.MULTIPLY
						&& !((ExpressionNode) left).hasBrackets()
						&& ExpressionNode.isConstantDouble(((ExpressionNode) left).getRight(), Math.PI)) {
					sb.append(leftStr);
				} else if (left.isLeaf() && !isSinglePowerArg(left, valueForm)) {
					appendWithBrackets(sb, leftStr, loc);
				} else {
					append(sb, leftStr, left, Operation.DIVIDE);
				}
				appendOptionalSpace(sb);
				sb.append("/");
				appendOptionalSpace(sb);
				// right wing
				if (right.isLeaf() && !isSinglePowerArg(right, valueForm)) {
					appendWithBrackets(sb, rightStr, loc);
				} else {
					append(sb, rightStr, right, Operation.POWER); // not +, -, *, /
				}
		}
		return sb.toString();
	}

	/**
	 * @param left
	 *            expression
	 * @param leftStr
	 *            serialized expression
	 * @return !left
	 */
	public String notString(ExpressionValue left, String leftStr, Localization loc) {
		StringBuilder sb = new StringBuilder();

		if (stringType.equals(StringType.CONTENT_MATHML)) {
			MathmlTemplate.mathml(sb, "<not/>", leftStr, null);
		} else {

			switch (stringType) {
				case CONTENT_MATHML:
					break;
				case LATEX:
					sb.append("\\neg ");
					break;

				case LIBRE_OFFICE:
					sb.append("neg ");
					break;

				case GIAC:
					sb.append("!");
					appendWithBrackets(sb, leftStr, loc);
					return sb.toString();

				default:
					sb.append(strNOT);
			}
			if (left.isLeaf()) {
				sb.append(leftStr);
			} else {
				appendWithBrackets(sb, leftStr, loc);
			}
		}
		return sb.toString();
	}

	/**
	 * @param sb
	 *            builder
	 * @param string
	 *            binary op name
	 * @param leftStr
	 *            first argument
	 * @param rightStr
	 *            second argument
	 */
	public static void appendOp(StringBuilder sb, String string, String leftStr, String rightStr) {
		sb.append(string);
		sb.append('(');
		sb.append(leftStr);
		sb.append(',');
		sb.append(rightStr);
		sb.append(')');
	}

	/**
	 * @param left
	 *            left expression
	 * @param right
	 *            right expression
	 * @param leftStr
	 *            left string
	 * @param rightStr
	 *            right string
	 * @return leftStr || rightStr for this string type
	 */
	public String orString(
			ExpressionValue left, ExpressionValue right, String leftStr, String rightStr) {
		StringBuilder sb = new StringBuilder();

		if (stringType.equals(StringType.CONTENT_MATHML)) {
			MathmlTemplate.mathml(sb, "<or/>", leftStr, rightStr);
		} else {
			append(sb, leftStr, left, Operation.OR);
			sb.append(' ');

			switch (stringType) {
				case LATEX:
					if (isInsertLineBreaks()) {
						sb.append("\\-");
					}
					sb.append("\\vee");
					break;
				case LIBRE_OFFICE:
					sb.append("or");
					break;

				case GIAC:
					sb.append("||");
					break;

				default:
					sb.append(strOR);
			}

			sb.append(' ');
			append(sb, rightStr, right, Operation.OR);
			// sb.append(rightStr);
		}
		return sb.toString();
	}

	/**
	 * @param left
	 *            left expression
	 * @param right
	 *            right expression
	 * @param leftStr
	 *            left string
	 * @param rightStr
	 *            right string
	 * @return leftStr XOR rightStr for this string type
	 */
	public String xorString(
			ExpressionValue left, ExpressionValue right, String leftStr, String rightStr) {
		StringBuilder sb = new StringBuilder();

		if (stringType.equals(StringType.CONTENT_MATHML)) {
			MathmlTemplate.mathml(sb, "<xor/>", leftStr, rightStr);
		} else if (stringType.equals(StringType.GIAC)) {
			// !! to convert number -> boolean
			// !!a != !!b
			sb.append("(!!(");
			sb.append(leftStr);
			sb.append(")!=!!(");
			sb.append(rightStr);
			sb.append("))");
		} else {
			append(sb, leftStr, left, Operation.XOR);
			sb.append(' ');

			switch (stringType) {
				case LATEX:
					if (isInsertLineBreaks()) {
						sb.append("\\-");
					}
					sb.append("\\oplus");
					break;
				case LIBRE_OFFICE:
					sb.append("xor");
					break;

				default:
					sb.append(strXOR);
			}

			sb.append(' ');
			append(sb, rightStr, right, Operation.XOR);
			// sb.append(rightStr);
		}
		return sb.toString();
	}

	/**
	 * @return &gt;= sign
	 */
	public String geqSign() {
		switch (getStringType()) {
			case LATEX:
				if (isInsertLineBreaks()) {
					return "\\-\\geq";
				}
				return "\\geq";
			case LIBRE_OFFICE:
			case GIAC:
				return ">=";
			default:
				return strGREATER_EQUAL;
		}
	}

	/**
	 * @return &lt;= sign
	 */
	public String leqSign() {
		switch (getStringType()) {
			case LATEX:
				if (isInsertLineBreaks()) {
					return "\\-\\leq";
				}
				return "\\leq";
			case LIBRE_OFFICE:
			case GIAC:
				return "<=";
			default:
				return strLESS_EQUAL;
		}
	}

	/**
	 * @return &gt; for this string type
	 */
	public String greaterSign() {
		if (hasType(StringType.LATEX) && isInsertLineBreaks()) {
			return "\\->";
		}
		return ">";
	}

	/**
	 * @return &lt; for this string type
	 */
	public String lessSign() {
		if (hasType(StringType.LATEX) && isInsertLineBreaks()) {
			return "\\-<";
		}
		return "<";
	}

	/**
	 * @return strict subset sign
	 */
	public String strictSubsetSign() {
		switch (getStringType()) {
			case LATEX:
				if (isInsertLineBreaks()) {
					return "\\-\\subset";
				}
				return "\\subset";
			case LIBRE_OFFICE:
				return "subset";
			default:
				return strIS_SUBSET_OF_STRICT;
		}
	}

	/**
	 * @return subset sign
	 */
	public String subsetSign() {
		switch (getStringType()) {
			case LATEX:
				if (isInsertLineBreaks()) {
					return "\\-\\subseteq";
				}
				return "\\subseteq";
			case LIBRE_OFFICE:
				return "subseteq";
			default:
				return strIS_SUBSET_OF;
		}
	}

	/**
	 * @return != sign
	 */
	public String notEqualSign() {
		switch (getStringType()) {
			case LATEX:
				if (isInsertLineBreaks()) {
					return "\\-\\neq";
				}
				return "\\neq";
			case LIBRE_OFFICE:
				return "<>";
			case GIAC:
				return "!=";

			default:
				return strNOT_EQUAL;
		}
	}

	/**
	 * @return == sign
	 */
	public String equalSign() {
		switch (getStringType()) {
			case LATEX:
				if (isInsertLineBreaks()) {
					return "\\-\\questeq ";
				}
				// #4068 changed from \stackrel{ \small ?}{=}
				return "\\questeq ";

			case LIBRE_OFFICE:
			case GIAC:
				return "=";
			default:
				return strEQUAL_BOOLEAN;
		}
	}

	/**
	 * @return sign for perpendicular lines
	 */
	public String perpSign() {

		switch (getStringType()) {
			case LATEX:
				if (isInsertLineBreaks()) {
					return "\\-\\perp";
				}
				return "\\perp";
			case LIBRE_OFFICE:
				return "ortho";
			default:
				return strPERPENDICULAR;
		}
	}

	/**
	 * @return sign for parallel lines
	 */
	public String parallelSign() {
		switch (getStringType()) {
			case LATEX:
				if (isInsertLineBreaks()) {
					return "\\-\\parallel";
				}
				return "\\parallel";
			case LIBRE_OFFICE:
				return "parallel";
			default:
				return strPARALLEL;
		}
	}

	/**
	 * Append left (op) right to the builder with brackets as needed.
	 *
	 * @param sb
	 *            builder
	 * @param left
	 *            left expression
	 * @param right
	 *            right expression
	 * @param operation
	 *            operation
	 * @param leftStr
	 *            serialized left expression
	 * @param rightStr
	 *            serialized right expression
	 * @param operationString
	 *            serialized operation
	 */
	public void infixBinary(
			StringBuilder sb,
			ExpressionValue left,
			ExpressionValue right,
			Operation operation,
			String leftStr,
			String rightStr,
			String operationString) {

		append(sb, leftStr, left, operation);
		appendOptionalSpace(sb);
		sb.append(operationString);
		appendOptionalSpace(sb);
		append(sb, rightStr, right, operation);
	}

	/**
	 * Serialize chained boolean operations, eg 2&gt;x&gt;1.
	 *
	 * @param left
	 *            left expression eg 2&gt;x
	 * @param right
	 *            right expression eg x&gt;1
	 *
	 * @param leftStr
	 *            serialized left expression
	 * @param rightStr
	 *            serialized right expression
	 * @param valueForm
	 *            whether to substitute variables
	 * @return 2&gt;x&gt;1 with appropriate brackets
	 *
	 */
	public String andIntervalString(
			ExpressionValue left,
			ExpressionValue right,
			String leftStr,
			String rightStr,
			boolean valueForm) {
		StringBuilder sb = new StringBuilder();
		if (stringType.equals(StringType.CONTENT_MATHML) || stringType.isGiac()) {
			return andString(left, right, leftStr, rightStr);
		}
		if (right.isExpressionNode()) {
			sb.append(expressionToString(left, valueForm));
			appendOptionalSpace(sb);
			switch (((ExpressionNode) right).getOperation()) {
				case LESS:
					sb.append(lessSign());
					break;
				case LESS_EQUAL:
					sb.append(leqSign());
					break;
				case GREATER:
					sb.append(greaterSign());
					break;
				case EQUAL_BOOLEAN:
					sb.append(equalSign());
					break;
				case NOT_EQUAL:
					sb.append(notEqualSign());
					break;
				case GREATER_EQUAL:
					sb.append(geqSign());
					break;
				case IS_SUBSET_OF:
					sb.append(subsetSign());
					break;
				case IS_SUBSET_OF_STRICT:
					sb.append(strictSubsetSign());
					break;
				case PARALLEL:
					sb.append(parallelSign());
					break;
				case PERPENDICULAR:
					sb.append(perpSign());
					break;
				default:
					Log.debug(((ExpressionNode) right).getOperation() + " invalid in chain");
			}
			appendOptionalSpace(sb);
			sb.append(expressionToString(((ExpressionNode) right).getRight(), valueForm));
			return sb.toString();
		}
		return andString(left, right, leftStr, rightStr);
	}

	private String expressionToString(ExpressionValue left, boolean valueForm) {
		return valueForm ? left.toValueString(this) : ExpressionNode.getLabelOrDefinition(left, this);
	}

	/**
	 * @param left
	 *            left expression
	 * @param right
	 *            right expression
	 * @param leftStr
	 *            left string
	 * @param rightStr
	 *            right string
	 * @return leftStr AND rightStr for this string type
	 */
	public String andString(
			ExpressionValue left, ExpressionValue right, String leftStr, String rightStr) {
		StringBuilder sb = new StringBuilder();
		if (stringType.equals(StringType.CONTENT_MATHML)) {
			MathmlTemplate.mathml(sb, "<and/>", leftStr, rightStr);
		} else if (stringType.isGiac()) {
			sb.append('(');
			append(sb, leftStr, left, Operation.AND);
			sb.append(" && ");
			append(sb, rightStr, right, Operation.AND);
			sb.append(')');
		} else {
			append(sb, leftStr, left, Operation.AND);

			sb.append(' ');
			switch (stringType) {
				case LATEX:
					if (isInsertLineBreaks()) {
						sb.append("\\-");
					}
					sb.append("\\wedge");
					break;

				case LIBRE_OFFICE:
					sb.append("and");
					break;

				case GIAC:
					sb.append("&&");
					break;

				default:
					sb.append(strAND);
			}
			sb.append(' ');

			append(sb, rightStr, right, Operation.AND);
		}
		return sb.toString();
	}

	/**
	 * @param left
	 *            left expression
	 * @param right
	 *            right expression
	 * @param leftStr
	 *            left string
	 * @param rightStr
	 *            right string
	 * @param valueForm
	 *            whether to substitute variables
	 * @param loc
	 *            localization
	 * @return leftStr || rightStr for this string type
	 */
	public String powerString(
			ExpressionValue left,
			ExpressionValue right,
			String leftStr,
			String rightStr,
			boolean valueForm,
			Localization loc) {
		StringBuilder sb;
		switch (stringType) {
			case CONTENT_MATHML:
				sb = new StringBuilder();
				MathmlTemplate.mathml(sb, "<power/>", leftStr, rightStr);
				return sb.toString();
			case SCREEN_READER_ASCII:
				return ScreenReader.power(leftStr, rightStr, loc);
			case GIAC:
				return powerStringGiac(leftStr, rightStr, left, right, valueForm);

			case LATEX:
			case LIBRE_OFFICE:
			default:
				// support for sin^2(x)
				if ((stringType.equals(StringType.LATEX) || stringType.equals(StringType.GEOGEBRA))
						&& left.isExpressionNode()
						&& isTrigFunction((ExpressionNode) left)
						&& right.isConstant()) {
					double indexD = right.evaluateDouble();

					// only positive integers
					// sin^-1(x) is arcsin
					// sin^-2(x) not standard notation
					if (indexD > 0 && DoubleUtil.isInteger(indexD)) {
						return trigPowerString(leftStr, rightStr, indexD);
					}
				}
				sb = new StringBuilder();

				// left wing
				if ((leftStr.charAt(0) != '-') && isSinglePowerArg(left, valueForm)
						|| left.isOperation(Operation.NROOT)
						|| left.isOperation(Operation.CBRT)) { // not +, -, *, /, ^,
					// e^x

					// we might need more brackets here #4764
					sb.append(leftStr);
				} else {
					appendWithBrackets(sb, leftStr, loc);
				}
				break;
		}

		// right wing
		switch (stringType) {
			case LATEX:
			case LIBRE_OFFICE:
				// print x^1 as x
				if ("1".equals(rightStr)) {
					break;
				}
				sb.append('^');

				// add brackets for eg a^b^c -> a^(b^c)
				boolean addParentheses = right.isOperation(Operation.POWER);

				sb.append('{');
				if (addParentheses) {
					appendWithBrackets(sb, rightStr, loc);
				} else {
					sb.append(rightStr);
				}
				sb.append('}');
				break;
			// rightStr already done in Giac
			case GIAC:
				break;
			case PSTRICKS:
			case PGF:
			case GEOGEBRA_XML:
				sb.append('^');
				appendWithBrackets(sb, rightStr, loc);
				break;

			default:
				if ((isSinglePowerArg(right, valueForm) && !isFraction(right))
						|| ((ExpressionNode.opID(right) > Operation.POWER.ordinal())
								&& (ExpressionNode.opID(right) != Operation.EXP.ordinal()))) {
					if (stringType == StringType.LINEAR_NOTATION) {
						sb.append('^');
						sb.append(rightStr);
					} else {
						// not +, -, *, /, ^, e^x
						try {
							// display integer powers as unicode superscript
							int i = Integer.parseInt(rightStr);
							StringUtil.numberToIndex(i, sb);
						} catch (RuntimeException e) {
							sb.append('^');
							sb.append(rightStr);
						}
					}
				} else {
					sb.append('^');
					appendWithBrackets(sb, rightStr, loc);
				}
		}
		return sb.toString();
	}

	/**
	 * Assumes that the string type is LaTeX or GGB, will not work for other types.
	 * @param leftStr base
	 * @param rightStr power
	 * @param indexD power as double (for unicode transform)
	 * @return e.g. sin^2(x)
	 */
	private String trigPowerString(String leftStr, String rightStr, double indexD) {
		boolean latex = stringType.equals(StringType.LATEX);
		int index = (int) Math.round(indexD);
		String leftStrTrimmed = leftStr.trim();
		StringBuilder sb = new StringBuilder();
		int spaceIndex = leftStrTrimmed.indexOf(latex ? ' ' : '(');
		sb.append(leftStrTrimmed, 0, spaceIndex);

		if (latex) {
			sb.append(" ^{");
			sb.append(rightStr);
			sb.append("}");
		} else {
			// alternative using Unicode
			sb.append(StringUtil.numberToIndex(index));
		}
		// everything except the "\\sin " or "sin"
		sb.append(leftStrTrimmed.substring(spaceIndex + (latex ? 1 : 0)));

		return sb.toString();
	}

	private String powerStringGiac(
			String leftStr,
			String rightStr,
			ExpressionValue left,
			ExpressionValue right,
			boolean valueForm) {
		StringBuilder sb = new StringBuilder();
		// if user types e^(ln(4.93)/1.14)
		// ie not Unicode.EULER_STRING
		// then it's ggbtmpvare here
		// Unicode.EULER_STRING is changed to just e

		// check for Unicode.EULER_STRING just in case

		if ("e".equals(leftStr) || Unicode.EULER_STRING.equals(leftStr)) {
			sb.append("exp(");
			sb.append(rightStr);
			sb.append(")");
			return sb.toString();
		}

		if (right.isExpressionNode()
				&& ((ExpressionNode) right).getOperation() == Operation.DIVIDE
				&& right.isConstant()) {
			ExpressionNode enR = (ExpressionNode) right;

			if (containsVariable(left) && !useSurdForFractionalPowers) {
				powerStringGiacWithCaret(sb, leftStr, enR, valueForm);
			} else {
				powerStringGiacWithSurd(sb, leftStr, enR, valueForm);
			}
		} else {

			sb.append("(");
			sb.append(leftStr);

			// if list && !matrix
			if (left.evaluatesToList() && left.getListDepth() != 2) {
				// make sure {1,2,3}^2 gives {1,4,9} rather than 14
				sb.append(").^(");
			} else {
				sb.append(")^(");
			}

			sb.append(rightStr);
			sb.append(")");
		}
		return sb.toString();
	}

	/**
	 * @param value ExpressionValue
	 * @return True if the passed ExpressionValue contains a Variable, FunctionVariable,
	 * or GeoDummyVariable
	 */
	private boolean containsVariable(ExpressionValue value) {
		return value.any(
				(v) -> v.isVariable() || v instanceof FunctionVariable || v instanceof GeoDummyVariable);
	}

	private void powerStringGiacWithCaret(
			StringBuilder sb, String leftStr, ExpressionNode right, boolean valueForm) {
		sb.append("((");
		sb.append(leftStr);
		sb.append(")^((");
		sb.append(expToString(right.getLeft(), valueForm));
		sb.append(")/(");
		sb.append(expToString(right.getRight(), valueForm));
		sb.append(")))");
	}

	private void powerStringGiacWithSurd(
			StringBuilder sb, String leftStr, ExpressionNode right, boolean valueForm) {
		// GGB-321
		sb.append("surd(");
		sb.append(leftStr);
		sb.append(',');
		// #4186: make sure we send value string to CAS
		sb.append(expToString(right.getRight(), valueForm));
		sb.append(")^(");
		sb.append(expToString(right.getLeft(), valueForm));
		sb.append(")");
	}

	/**
	 * Checks for composite expressions and numbers like -5, 2*10^5
	 * @param val expression value
	 * @param valueForm whether construction elements are printed as value (rather than label)
	 * @return whether val can be used as an argument for power/factorial without brackets
	 */
	public boolean isSinglePowerArg(ExpressionValue val, boolean valueForm) {
		if (val instanceof MySpecialDouble) {
			return !((MySpecialDouble) val).isScientificNotation();
		}
		if (isLatex() && printsAsCommand(val.unwrap(), valueForm, Command::needsBracketsForSuffix)) {
			return false;
		}
		if (valueForm && val instanceof GeoNumeric) {
			ExpressionNode definition = ((GeoNumeric) val).getDefinition();
			return definition == null || !definition.isFraction();
		} else {
			return val.isLeaf();
		}
	}

	private static boolean printsAsCommand(
			ExpressionValue value, boolean valueForm, BiPredicate<String, Integer> condition) {
		if (value instanceof Command command) {
			return condition.test(command.getName(), command.getArgumentNumber());
		}
		if (valueForm || !(value instanceof GeoElement geo) || geo.isLabelSet()) {
			return false;
		}
		AlgoElement algo = geo.getParentAlgorithm();
		return algo != null
				&& algo.usesLaTeXTemplate()
				&& condition.test(algo.getClassName().getCommand(), algo.getInputLength());
	}

	private boolean endsWithSumOrProduct(ExpressionValue value, boolean valueForm) {
		if (!isLatex()) {
			return false;
		}
		ExpressionValue unwrapped = value.unwrap();
		if (unwrapped instanceof ExpressionNode node) {
			return switch (node.getOperation()) {
				case PLUS, MINUS, MULTIPLY -> endsWithSumOrProduct(node.getRight(), valueForm);
				case FUNCTION, FUNCTION_NVAR -> endsWithSumOrProduct(node.getLeft(), valueForm);
				default -> false;
			};
		}
		return printsAsCommand(unwrapped, valueForm, Command::isSumOrProductWithLimits);
	}

	private boolean isTrigFunction(ExpressionNode expr) {
		switch (expr.getOperation()) {
			case SIN:
			case COS:
			case TAN:
			case SEC:
			case CSC:
			case COT:
			case SINH:
			case COSH:
			case TANH:
			case SECH:
			case CSCH:
			case COTH:
				return true;
			default:
				return false;
		}
	}

	/**
	 * Append expression to builder, add brackets.
	 *
	 * @param sb
	 *            builder
	 * @param expression
	 *            serialized expression (String)
	 */
	public void appendWithBrackets(StringBuilder sb, String expression, Localization loc) {
		sb.append(leftBracket(loc));
		sb.append(expression);
		sb.append(rightBracket(loc));
	}

	/**
	 * Converts 5.1E-20 to 5.1*10^(-20) or 5.1 \cdot 10^{-20} depending on
	 * current print form
	 *
	 * @param scientificStr
	 *            string in scientific notation
	 * @return formatted string in scientific notation (except for Giac)
	 */
	public String convertScientificNotation(String scientificStr) {

		// for Giac, don't want 3E3 or 3*10^3
		if (hasCASType()) {
			return convertScientificNotationGiac(scientificStr);
		}
		// in XML we write the original to avoid brackets and priority problems
		// #4764
		if (hasType(StringType.GEOGEBRA_XML)) {
			return scientificStr;
		}

		StringBuilder sb = new StringBuilder(scientificStr.length() * 2);
		char bracket = '\0';
		for (int i = 0; i < scientificStr.length(); i++) {
			char ch = scientificStr.charAt(i);
			if (ch == 'E') {
				if (hasType(StringType.LATEX)) {
					sb.append(" \\cdot 10^{");
					bracket = '}';
				} else {
					sb.append("*10^(");
					bracket = ')';
				}
			} else if (ch != '+') {
				sb.append(ch);
			}
		}
		if (bracket != '\0') {
			sb.append(bracket);
		}
		return sb.toString();
	}

	/**
	 * Converts e.g. 3E+222 to 3.00 * 10^222 - only for {@link StringType#GEOGEBRA}
	 * @param scientificStr String in scientific notation
	 * @return Formatted string in scientific notation using m*10^n
	 */
	public String convertScientificNotationForDisplay(String scientificStr) {
		if (stringType == StringType.LATEX) {
			return convertScientificNotation(scientificStr);
		}
		// non-display types like Giac, PSTRICKS, XML, ... preserved
		if (stringType != StringType.GEOGEBRA || !localizeCmds) {
			return scientificStr;
		}

		StringBuilder sb = new StringBuilder(scientificStr.length() * 2);
		boolean eFound = false;
		for (int i = 0; i < scientificStr.length(); i++) {
			char ch = scientificStr.charAt(i);
			if (ch == 'E') {
				sb.append(" ").append(Unicode.CENTER_DOT).append(" 10");
				eFound = true;
			} else if (eFound && ch >= '0' && ch <= '9') {
				sb.append(Unicode.numberToSuperscript(ch - '0'));
			} else if (eFound && ch == '-') {
				sb.append(Unicode.SUPERSCRIPT_MINUS);
			} else if (ch != '+') {
				sb.append(ch);
			}
		}
		return sb.toString();
	}

	/**
	 * Converts e.g. 1234 to 1.234 * 10^3, 1234567 to 1.234567 * 10^6
	 * @param value Value
	 * @param formatBaseNumber Function used to format the base number
	 * @return Formatted string in engineering notation using m*10^n, where n is restricted
	 * to multiples of three
	 */
	public String convertEngineeringNotationForDisplay(
			double value, Function<Double, String> formatBaseNumber) {
		return EngineeringNotationString.format(value, stringType, formatBaseNumber);
	}

	/**
	 * Convert 3E3 to 3000 convert 3.33 to 333/100 convert 3E-3 to 3/1000.
	 *
	 * @param originalString
	 *            raw number string
	 * @return decimal fraction
	 */
	public String convertScientificNotationGiac(String originalString) {

		if (isNumeric()) {
			return originalString.replace('E', 'e');
		}

		if (originalString.contains("E-")) {

			String[] s = originalString.split("E-");

			int i = Integer.parseInt(s[1]);

			int dotIndex = s[0].indexOf('.');

			if (dotIndex > -1) {
				// eg 2.22E-100
				i += s[0].length() - dotIndex - 1;
				s[0] = s[0].replace(".", "");
			}

			// brackets just in case
			// 2^2.2E-1 is different to 2^22/100
			return "(" + s[0] + "/1" + StringUtil.repeat('0', i) + ")";

		} else if (originalString.contains("E")) {
			String[] s = originalString.split("E");

			int i = Integer.parseInt(s[1]);

			int dotIndex = s[0].indexOf('.');

			if (dotIndex > -1) {
				// eg 2.22E100 need i=98
				i -= s[0].length() - dotIndex - 1;
				s[0] = s[0].replace(".", "");
			}
			// c: -5116.91572736879x^2 - 15556.1551078899x y -
			// 11496.6010564053y^2
			// - 2234610.47543873x - 3369532.76964123y = 243297252.338397
			// d: -19182.5685338018x^2 - 7781.50649444574x y -
			// 639.272043575625y^2
			// - 5784784.13901330x - 1154843.72376044y = 435372862.870553
			// Intersect[c, d]
			// eg 4.35372862870553E8
			// need to add decimal point back in
			if (i < 0) {
				return "(" + s[0] + "/1" + StringUtil.repeat('0', -i) + ")";
			}

			if (i == 0) {
				return s[0];
			}

			return s[0] + StringUtil.repeat('0', i);
		}

		int dotIndex = originalString.indexOf('.');

		if (dotIndex > -1) {

			// eg 4.4%
			if (originalString.endsWith("%")) {
				return "("
						+ originalString.substring(0, originalString.length() - 1).replace(".", "")
						+ "/1" + StringUtil.repeat('0', originalString.length() - dotIndex)
						+ ")";
			}

			// eg 2.22 -> (222/100) or 02.22 -> (222/100)
			return "("
					+ originalString.replace(".", "").replaceFirst("^0+(?!$)", "")
					+ "/1" + StringUtil.repeat('0', originalString.length() - dotIndex - 1)
					+ ")";
		}

		// #5500 %], %%), %%%) have special meanings in Giac, eg [[a:=3%],a][1]
		// doesn't work
		// so wrap in brackets with a space just to make sure
		if (originalString.endsWith("%")) {
			return "(" + originalString + " )";
		}
		// simple integer, no need to change
		return originalString;
	}

	/**
	 * @return whether to print decimals equal to 3.14... as pi
	 */
	public boolean allowPiHack() {
		return this.allowPiHack;
	}

	/**
	 * @return true if prints sqrt in unicode
	 */
	public boolean printsUnicodeSqrt() {
		return printsUnicodeSqrt;
	}

	/**
	 * Split eg 3.1E10 to 3.1 and 10; keep small numbers.
	 *
	 * @param decimal
	 *            number
	 * @param kernel
	 *            kernel
	 * @param parts
	 *            splits of the number
	 * @return (coefficient, exponent) or (number, null)
	 */
	public static String[] printLimitedWidth(double decimal, Kernel kernel, String[] parts) {
		if (Math.abs(decimal) < 1E4 && (Math.abs(decimal) > 1E-4 || DoubleUtil.isZero(decimal))) {
			parts[0] = kernel.format(decimal, defaultTemplate);
			parts[1] = null;
			return parts;
		}
		StringTemplate stl = StringTemplate.printScientific(StringType.GEOGEBRA, 2, false);

		// returns string like 3456E-7
		String str = kernel.format(decimal, stl);

		return str.split("E");
	}

	/**
	 * Overridden in subtypes; by default does nothing.
	 *
	 * @param string
	 *            string
	 * @return escaped string
	 */
	public String escapeString(String string) {
		return string;
	}

	/**
	 * @return whether to print NaN as ?
	 */
	public boolean hasQuestionMarkForNaN() {
		return this.questionMarkForNaN;
	}

	/**
	 * Append left curly bracket to the builder
	 *
	 * @param sb
	 *            builder
	 */
	public void leftCurlyBracket(StringBuilder sb, Localization loc) {
		if (hasType(StringType.LATEX)) {
			sb.append("\\left\\{");
		} else if (hasType(StringType.SCREEN_READER_ASCII)) {
			sb.append(ScreenReader.getOpenBrace(loc));
		} else {
			sb.append("{");
		}
	}

	/**
	 * Append right curly bracket to the builder
	 *
	 * @param sb
	 *            builder
	 */
	public void rightCurlyBracket(StringBuilder sb, Localization loc) {
		if (hasType(StringType.LATEX)) {
			sb.append("\\right\\}");
		} else if (hasType(StringType.SCREEN_READER_ASCII)) {
			sb.append(ScreenReader.getCloseBrace(loc));
		} else {
			sb.append("}");
		}
	}

	/**
	 * @return true if numeric rather than exact is required eg 1.23 for
	 *         NSolve[] in the CAS View rather than changing to 123/100 for most
	 *         other commands
	 */
	public boolean isNumeric() {
		return numeric;
	}

	/**
	 * @return whether symbolic fractions should be printed as fractions
	 */
	public boolean supportsFractions() {
		return supportsFractions;
	}

	/**
	 * @param fractions
	 *            whether to support fractions
	 * @return copy of this template with given fraction support
	 */
	public StringTemplate deriveWithFractions(boolean fractions) {
		if (supportsFractions == fractions) {
			return this;
		}

		StringTemplate ret = this.copy();
		ret.supportsFractions = fractions;
		return ret;
	}

	/**
	 * @param questionMark whether to use "?" for Double.NaN
	 * @return copy of this template with adjusted question mark flag
	 */
	public StringTemplate deriveWithQuestionmark(boolean questionMark) {
		if (questionMarkForNaN == questionMark) {
			return this;
		}

		StringTemplate ret = this.copy();
		ret.questionMarkForNaN = questionMark;
		return ret;
	}

	/**
	 *
	 * GGB-1106
	 *
	 * @param s
	 *            number to pad
	 * @param phantom
	 *            whether to make extra digits invisible (just for padding)
	 * @param defaultDigits
	 *            default if not set explicitly for the GeoText
	 * @param suffix
	 *            string suffix eg %
	 * @return number padded, eg 1 padded to 1.00 (2dp) and wrapped in \texttt
	 *         (monospace font)
	 */
	public String padZerosAfterDecimalPoint(
			String s, boolean phantom, int defaultDigits, String suffix) {

		if (!StringUtil.isNumber(s)) {
			if (!phantom) {
				return wrapInTexttt(s);
			}
			return wrapInTexttt(s + wrapInPhantom("." + StringUtil.string("0", defaultDigits), ""));
		}

		int length = s.length();
		int pointPos = length - s.indexOf('.') - 1;

		int digits = nf == null ? defaultDigits : nf.getMaximumFractionDigits();
		int zerosToAdd = digits - pointPos;

		if (pointPos >= length) {

			if (digits == 0) {
				return wrapInTexttt(s + suffix);
			}

			if (phantom) {
				return wrapInTexttt(s + wrapInPhantom("." + StringUtil.string("0", digits), suffix));
			}
			return wrapInTexttt(s + "." + StringUtil.string("0", digits) + suffix);
		}

		if (zerosToAdd == 0) {
			return wrapInTexttt(s + suffix);
		}

		if (zerosToAdd < 0) {
			Log.error("problem in TableText[] " + s);
		}

		if (phantom) {
			return wrapInTexttt(s + wrapInPhantom(StringUtil.string("0", zerosToAdd), suffix));
		}

		return wrapInTexttt(s + StringUtil.string("0", zerosToAdd) + suffix);
	}

	/**
	 * @param s
	 *            input
	 * @return input wrapped in texttt{}
	 */
	private static String wrapInTexttt(String s) {
		return "\\texttt{" + s + "}";
	}

	/**
	 * GGB-1106 \texttt{\phantom{}} doesn't seem to work,
	 * \texttt{\phantom{\texttt{}}} seems OK
	 *
	 * @param s
	 *            string to wrap
	 * @return wrapped string
	 */
	private static String wrapInPhantom(String s, String prefix) {
		return prefix + "\\phantom{\\texttt{" + s + "}}";
	}

	/**
	 * @return whether to use English quotes instead of "
	 */
	public boolean niceQuotes() {
		return niceQuotes;
	}

	/**
	 * @return " or English opening quote
	 */
	public char getOpenQuote() {
		if (niceQuotes || stringType.equals(StringType.LATEX)) {
			return Unicode.OPEN_DOUBLE_QUOTE;
		}
		return '\"';
	}

	/**
	 * @return " or English closing quote
	 */
	public char getCloseQuote() {
		if (niceQuotes || stringType.equals(StringType.LATEX)) {
			return Unicode.CLOSE_DOUBLE_QUOTE;
		}
		return '\"';
	}

	/**
	 *
	 * @return ")" or, for XML, "]"
	 */
	public String rightCommandBracket(Localization loc) {
		return isPrintLocalizedCommandNames() || shouldPrintMethodsWithParenthesis
				? rightBracket(loc)
				: rightSquareBracket();
	}

	/**
	 *
	 * @return "(" or, for XML, "["
	 */
	public String leftCommandBracket(Localization loc) {
		return isPrintLocalizedCommandNames() || shouldPrintMethodsWithParenthesis
				? leftBracket(loc)
				: leftSquareBracket();
	}

	/**
	 * @return ^2 for this string type
	 */
	public String squared() {
		switch (getStringType()) {
			case LATEX:
				return "^{2}";

			case GIAC:
				return "^2";

			default:
				return "\u00b2";
		}
	}

	/**
	 * @return true TODO remove this?
	 */
	public boolean degreeMode() {
		return true;
	}

	/**
	 *
	 * @param kernel
	 *            kernel
	 * @return "asin" or "asind" as appropriate
	 */
	public String asind(Kernel kernel) {
		if (changeArcTrig && kernel.degreesMode()) {
			return "asin";
		}
		return "asind";
	}

	/**
	 *
	 * @param kernel
	 *            kernel
	 * @return "acos" or "acosd" as appropriate
	 */
	public String acosd(Kernel kernel) {
		if (changeArcTrig && kernel.degreesMode()) {
			return "acos";
		}
		return "acosd";
	}

	/**
	 *
	 * @param kernel
	 *            kernel
	 * @return "atan" or "atand" as appropriate
	 */
	public String atand(Kernel kernel) {
		if (changeArcTrig && kernel.degreesMode()) {
			return "atan";
		}
		return "atand";
	}

	/**
	 * Turns on or off command name localization
	 * @deprecated use deriveWithLocalizedCommands
	 * @param localizeCmds If false, the command names won't be localized,
	 *                        otherwise they will be localized
	 */
	@Deprecated
	public void setLocalizeCmds(boolean localizeCmds) {
		this.localizeCmds = localizeCmds;
	}

	/**
	 * @param localize whether to localize commands (and functions)
	 * @return derived template with given command localization setting
	 */
	public StringTemplate deriveWithLocalizedCommands(boolean localize) {
		if (localize == localizeCmds) {
			return this;
		}
		StringTemplate copy = copy();
		copy.localizeCmds = localize;
		return copy;
	}

	/**
	 * @return degree symbol
	 */
	public String getDegree() {
		switch (stringType) {
			case GIAC:
				return "pi/180";
			case LATEX:
				return "^{\\circ}";
			case SCREEN_READER_ASCII:
				return "degree";
		}
		return Unicode.DEGREE_STRING;
	}

	/**
	 * @return degree symbol, plural form for screen reader
	 */
	public String getDegrees() {
		return stringType == StringType.SCREEN_READER_ASCII ? "degrees" : getDegree();
	}

	/**
	 * @return name for euler-mascheroni constant
	 */
	public String getEulerGamma() {
		switch (stringType) {
			case GIAC:
				return "euler\\_gamma";
			case LATEX:
				return "\\mathit{e_{\\gamma}}";
			case SCREEN_READER_ASCII:
				return "euler gamma";
		}
		return Unicode.EULER_GAMMA_STRING;
	}

	/**
	 * @return name for euler number
	 */
	public String getEulerNumber() {
		switch (stringType) {
			case GIAC:
				return "e";
			case LATEX:
				return "\\textit{e}";
			case SCREEN_READER_ASCII:
				return "euler number";
		}
		return Unicode.EULER_STRING;
	}

	/**
	 * Sets whether the parameters of the methods should be printed in parenthesis
	 * (rather than square brackets).
	 *
	 * @param shouldPrintMethodsWithParenthesis If true, the parameters of the methods
	 *                                          will be printed inside parenthesis,
	 *                                          otherwise these might be printed
	 *                                          inside square brackets
	 *                                          (if the localization of the commands is turned off).
	 */
	public void setPrintMethodsWithParenthesis(boolean shouldPrintMethodsWithParenthesis) {
		this.shouldPrintMethodsWithParenthesis = shouldPrintMethodsWithParenthesis;
	}

	/**
	 * @return equal sign with appropriate whitespace symbols
	 */
	public String getEqualsWithSpace() {
		if (forEditorParser) {
			return "=";
		}
		return stringType == StringType.LATEX ? "\\, = \\," : " = ";
	}

	/**
	 * @return whether string type is LaTeX
	 */
	public boolean isLatex() {
		return stringType.equals(StringType.LATEX);
	}

	/**
	 * TODO move out
	 * @param value value
	 * @return whether the value is radian
	 */
	public boolean isRad(ExpressionValue value) {
		return value.toString(this).equals(RAD);
	}

	/**
	 * Appends brackets to log argument if necessary
	 *
	 * @param sb
	 *            builder
	 * @param str
	 *            serialized expression
	 * @param left
	 *            left subtree
	 */
	public void addLogBracketsIfNecessary(StringBuilder sb, String str, ExpressionValue left) {
		if ((forEditorParser || stringType == StringType.LATEX) && left.isOperation(Operation.ABS)) {
			sb.append(str);
		} else {
			appendWithBrackets(sb, str, left.getLocalization());
		}
	}

	/**
	 * @return whether to allow "y=" instead of "f(x,...)=" for functions
	 */
	public boolean allowShortLhs() {
		return allowShortLhs;
	}

	/**
	 * Appends localized comma to a StringBuilder
	 * @param sb builder
	 * @param localization localization
	 */
	public void getCommaOptionalSpace(StringBuilder sb, Localization localization) {
		if (hasType(StringType.SCREEN_READER_ASCII)) {
			sb.append(ScreenReader.getComma(localization));
		} else {
			sb.append(localization.getComma());
			if (isLatex()) {
				sb.append(LATEX_THICK_SPACE);
			} else {
				appendOptionalSpace(sb);
			}
		}
	}

	public boolean isForEditorParser() {
		return forEditorParser;
	}

	/**
	 * @return whether this is for one of the screenreaders (ASCII or Unicode)
	 */
	public boolean isScreenReader() {
		return stringType == StringType.SCREEN_READER_ASCII
				|| stringType == StringType.SCREEN_READER_UNICODE;
	}

	public char getPointCoordBar() {
		return pointCoordBar;
	}

	/**
	 * @return copy of this with display style = true
	 */
	public StringTemplate deriveWithDisplayStyle() {
		assert stringType == StringType.LATEX;
		StringTemplate copy = copy();
		copy.displayStyle = true;
		return copy;
	}

	/**
	 * @return Copy of this that does not use surd for fractional powers
	 * @apiNote It only makes a difference if {@code stringType} is {@link StringType#GIAC}.
	 */
	public StringTemplate deriveWithoutSurds() {
		StringTemplate copy = copy();
		copy.useSurdForFractionalPowers = false;
		return copy;
	}

	/**
	 * @return whether to print matrices and vectors in display style (=multiple lines)
	 */
	public boolean isDisplayStyle() {
		return displayStyle;
	}

	/**
	 * @param piString - pi string
	 * @return approximate pi template for CAS
	 */
	public StringTemplate deriveWithPi(String piString) {
		StringTemplate copy = copy();
		copy.printFormPI = piString;
		return copy;
	}

	/**
	 * @return Copy of this that forces the display of the engineering notation
	 */
	public StringTemplate deriveWithEngineeringNotation() {
		StringTemplate copy = copy();
		copy.displayEngineeringNotation = true;
		return copy;
	}

	/**
	 * @return Whether the engineering notation should be displayed
	 */
	public boolean shouldDisplayEngineeringNotation() {
		return displayEngineeringNotation;
	}

	/**
	 * @param strToString formatted number
	 * @return number with - replaced for current string template
	 */
	public String fixMinus(String strToString) {
		if (stringType == ExpressionNodeConstants.StringType.SCREEN_READER_UNICODE) {
			return strToString.replace("-", String.valueOf(Unicode.MINUS));
		}
		return strToString;
	}

	/**
	 * @param settings settings defining coordinate style
	 * @return delimiter for cartesian coordinates
	 */
	public String getCartesianDelimiter(@Nullable GeneralSettings settings) {
		if (isLatex()) {
			String delimiter =
					isAustrianCoordStyle(settings) ? LATEX_THICK_SPACE + getPointCoordBar() : ",";
			return delimiter + LATEX_THICK_SPACE;
		}
		String delimiter =
				isAustrianCoordStyle(settings) ? (getOptionalSpace() + getPointCoordBar()) : ",";
		return delimiter + getOptionalSpace();
	}

	private boolean isAustrianCoordStyle(GeneralSettings settings) {
		return settings != null && settings.getCoordFormat() == Kernel.COORD_STYLE_AUSTRIAN;
	}

	/**
	 * @return whether to use keyboard template for points
	 */
	public boolean usePointTemplate() {
		// feature flag applied in getter rather than initializer
		// because of static references (tests)
		return usePointTemplate && forEditorParser;
	}

	/**
	 * @return whether conditional functions are printed in the editor syntax for
	 * piecewise functions
	 */
	public boolean usePiecewiseTemplate() {
		// feature flag applied in getter rather than initializer
		// because of static references (tests)
		return usePiecewiseTemplate
				&& forEditorParser
				&& PreviewFeature.isAvailable(PreviewFeature.MATH_TEMPLATES);
	}

	/**
	 * @return copy of this with point template turned off
	 */
	public StringTemplate deriveWithoutPointTemplate() {
		StringTemplate copy = copy();
		copy.usePointTemplate = false;
		return copy;
	}

	/**
	 * @return copy of this with piecewise template turned off
	 */
	public StringTemplate deriveWithoutPiecewiseTemplate() {
		StringTemplate copy = copy();
		copy.usePiecewiseTemplate = false;
		return copy;
	}

	/**
	 * @return Copy of this with {@code omitSpaceInCoefficientProducts} turned on.
	 */
	public StringTemplate deriveWithOmittedSpaceInCoefficientProducts() {
		if (omitSpaceInCoefficientProducts) {
			return this;
		}
		StringTemplate copy = copy();
		copy.omitSpaceInCoefficientProducts = true;
		return copy;
	}

	/**
	 * @return colon used for assignment, with appropriate spacing
	 */
	public String getColonAssignment() {
		return isLatex() ? "\\mathpunct{:}\\," : ": ";
	}
}
