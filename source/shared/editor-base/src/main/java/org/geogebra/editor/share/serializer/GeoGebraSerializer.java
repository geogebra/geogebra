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

package org.geogebra.editor.share.serializer;

import org.geogebra.editor.share.catalog.Tag;
import org.geogebra.editor.share.editor.EditorFeatures;
import org.geogebra.editor.share.io.latex.ParseException;
import org.geogebra.editor.share.io.latex.Parser;
import org.geogebra.editor.share.tree.ArrayNode;
import org.geogebra.editor.share.tree.CharPlaceholderNode;
import org.geogebra.editor.share.tree.CharacterNode;
import org.geogebra.editor.share.tree.Formula;
import org.geogebra.editor.share.tree.FunctionNode;
import org.geogebra.editor.share.tree.InternalNode;
import org.geogebra.editor.share.tree.Node;
import org.geogebra.editor.share.tree.SequenceNode;
import org.geogebra.editor.share.util.IntegralHelper;
import org.geogebra.editor.share.util.PiecewiseHelper;
import org.geogebra.editor.share.util.SumProductHelper;
import org.geogebra.editor.share.util.Unicode;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.himamis.retex.renderer.share.platform.FactoryProvider;

/**
 * Serializes internal formulas representation into GeoGebra string
 */
public class GeoGebraSerializer extends SerializerAdapter {

	private final @Nullable EditorFeatures editorFeatures;

	private String leftBracket = "[";
	private String rightBracket = "]";
	private String comma = ",";
	private boolean showPlaceholderAsQuestionmark;
	private boolean useTemplates = true;
	private boolean skipTrailingOperator;

	public GeoGebraSerializer(@Nullable EditorFeatures editorFeatures) {
		this.editorFeatures = editorFeatures;
	}

	/**
	 * @param skipTrailingOperator whether to drop a trailing "+", "-" or "*"
	 */
	public void setSkipTrailingOperator(boolean skipTrailingOperator) {
		this.skipTrailingOperator = skipTrailingOperator;
	}

	/**
	 * @param c math formula fragment
	 * @param editorFeatures editor feature set
	 * @return string
	 */
	public static String serialize(Node c, @Nullable EditorFeatures editorFeatures) {
		return new GeoGebraSerializer(editorFeatures)
				.serialize(c, new StringBuilder())
				.toString();
	}

	@Override
	void serialize(CharacterNode characterNode, StringBuilder stringBuilder) {
		char unicode = characterNode.getUnicode();
		if (unicode == ',' && !isCommaNeeded(characterNode)) {
			stringBuilder.append(comma);
		} else if (shouldAppendDerivative(characterNode)) {
			appendDerivative(characterNode, stringBuilder);
		} else {
			stringBuilder.append(characterNode.getUnicodeString());
		}
	}

	private boolean isCommaNeeded(CharacterNode token) {
		Node child = token;
		InternalNode parent = token.getParent();
		while (parent != null) {
			if (parent instanceof ArrayNode node) {
				char openKey = node.getOpenDelimiter().getCharacter();
				return openKey == '(' || openKey == '{';
			}
			if (parent instanceof FunctionNode node) {
				return (node.getName() == Tag.APPLY || node.getName() == Tag.APPLY_SQUARE)
						&& child.getParentIndex() == 1;
			}
			if (parent instanceof SequenceNode node && node.isKeepCommas()) {
				return true;
			}
			child = parent;
			parent = parent.getParent();
		}
		return false;
	}

	/**
	 * When using the special keyboard, entering the keys used for the minutes or seconds should
	 * enable usage of the first or second derivative when appropriate.
	 * @param characterNode character
	 * @return Whether the symbol used for first (') or second ('') derivative should be appended
	 * instead of the unicode symbol for the minutes or seconds.
	 */
	private boolean shouldAppendDerivative(CharacterNode characterNode) {
		if (!"\u2032\u2033".contains(characterNode.getUnicodeString())) {
			return false;
		}
		InternalNode parent = characterNode.getParent();
		int indexOfPreviousCharacter = parent.indexOf(characterNode) - 1;
		if (indexOfPreviousCharacter < 0
				|| !(parent.getChild(indexOfPreviousCharacter) instanceof CharacterNode)) {
			return false;
		}
		CharacterNode previous = (CharacterNode) parent.getChild(indexOfPreviousCharacter);
		return previous.isLetter() || "\u2032\u2033'".contains(previous.getUnicodeString());
	}

	/**
	 * Appends the characters used for the first (') or second ('') derivative.
	 * @param characterNode character
	 * @param stringBuilder Output StringBuilder
	 */
	private void appendDerivative(CharacterNode characterNode, StringBuilder stringBuilder) {
		char unicode = characterNode.getUnicode();
		stringBuilder.append(unicode == '\u2032' ? "'" : "''");
	}

	@Override
	void serialize(FunctionNode functionNode, StringBuilder stringBuilder) {
		Tag mathFunctionName = functionNode.getName();
		switch (mathFunctionName) {
			case SUPERSCRIPT:
			case SUBSCRIPT:
				StringBuilder scriptArgument = new StringBuilder();
				serialize(functionNode.getChild(0), scriptArgument);
				String trimmed = scriptArgument.toString().trim();

				if (!trimmed.isEmpty()) {
					if (mathFunctionName == Tag.SUPERSCRIPT) {
						stringBuilder.append("^(").append(trimmed).append(")");
					} else {
						stringBuilder.append("_{").append(trimmed).append("}");
					}
				}
				break;
			case FRAC:
				if (buildMixedNumber(stringBuilder, functionNode)) {
					break;
				}
				stringBuilder.append("((");
				serialize(functionNode.getChild(0), stringBuilder);
				stringBuilder.append(")/(");
				serialize(functionNode.getChild(1), stringBuilder);
				stringBuilder.append("))");
				break;
			case RECURRING_DECIMAL:
				StringBuilder recurringDigits = new StringBuilder();
				serialize(functionNode.getChild(0), recurringDigits);
				for (int i = 0; i < recurringDigits.length(); i++) {
					if (i > 0) {
						stringBuilder.append(Unicode.OVERLINE);
					}
					stringBuilder.append(recurringDigits.charAt(i));
				}
				if (functionNode.getChild(0).size() != 0) {
					stringBuilder.append(Unicode.OVERLINE);
				}
				break;
			case LOG:
				if (functionNode.getChild(0).size() == 0) {
					appendSingleArg("log", functionNode, stringBuilder, 1);
					break;
				}
				generalFunction(functionNode, stringBuilder);
				break;
			case LOG_POWER:
				if (functionNode.getChild(0).size() == 0) {
					appendSingleArg("log", functionNode, stringBuilder, 2);
					stringBuilder.append("^(");
					serialize(functionNode.getChild(1), stringBuilder);
					stringBuilder.append(')');
					break;
				}
				stringBuilder.append("log(");
				serialize(functionNode.getChild(0), stringBuilder);
				stringBuilder.append(",");
				serialize(functionNode.getChild(2), stringBuilder);
				stringBuilder.append(")^(");
				serialize(functionNode.getChild(1), stringBuilder);
				stringBuilder.append(')');
				break;
			case NROOT:
				if (functionNode.getChild(0).size() == 0) {
					appendSingleArg("sqrt", functionNode, stringBuilder, 1);
					break;
				}
				maybeInsertTimes(functionNode, stringBuilder);
				stringBuilder.append("nroot(");
				serialize(functionNode.getChild(1), stringBuilder);
				stringBuilder.append(",");
				serialize(functionNode.getChild(0), stringBuilder);
				stringBuilder.append(')');
				break;
			case APPLY:
			case APPLY_SQUARE:
				maybeInsertTimes(functionNode, stringBuilder);
				serialize(functionNode.getChild(0), stringBuilder);
				serializeArgs(functionNode, stringBuilder, 1);
				break;
			case INTEGRAL:
			case N_INTEGRAL:
			case INTEGRAL_SYMBOLIC:
				StringBuilder lowerLimit = new StringBuilder();
				StringBuilder upperLimit = new StringBuilder();
				serialize(functionNode.getChild(IntegralHelper.LOWER_LIMIT), lowerLimit);
				serialize(functionNode.getChild(IntegralHelper.UPPER_LIMIT), upperLimit);
				maybeInsertTimes(functionNode, stringBuilder);
				stringBuilder.append(functionNode.getName().getKey()).append('(');
				serialize(functionNode.getChild(IntegralHelper.INTEGRAND), stringBuilder);
				if (!functionNode.isIntegralAutoDefaultVariable()
						&& functionNode.getChild(IntegralHelper.VARIABLE).size() != 0) {
					stringBuilder.append(',');
					serialize(functionNode.getChild(IntegralHelper.VARIABLE), stringBuilder);
				}
				if (IntegralHelper.hasLimits(functionNode.getName())
						&& (lowerLimit.length() != 0 || upperLimit.length() != 0)) {
					stringBuilder.append(',').append(lowerLimit).append(',').append(upperLimit);
				}
				stringBuilder.append(')');
				break;
			case SUM, PRODUCT:
				// "variable = start value" provides two arguments
				StringBuilder startValue = new StringBuilder();
				serialize(functionNode.getChild(SumProductHelper.START_VALUE), startValue);
				String variableAndStartValue = startValue.toString().replaceFirst("=|$", ",");
				maybeInsertTimes(functionNode, stringBuilder);
				stringBuilder.append(functionNode.getName() == Tag.SUM ? "Sum(" : "Product(");
				serialize(functionNode.getChild(SumProductHelper.EXPRESSION), stringBuilder);
				stringBuilder.append(',').append(variableAndStartValue).append(',');
				serialize(functionNode.getChild(SumProductHelper.END_VALUE), stringBuilder);
				stringBuilder.append(')');
				break;
			case PIECEWISE:
				serializePiecewise(functionNode, stringBuilder);
				break;
			case VECTOR:
			case POINT:
			case POINT_AT:
				if (!useTemplates) {
					serializeArgs(functionNode, stringBuilder, 0);
					break;
				}
			// $FALL-THROUGH$
			case DEF_INT:
			case SUM_EQ:
			case PROD_EQ:
			case LIM_EQ:
			case VEC:
			case ATOMIC_POST:
			case ATOMIC_PRE:
				stringBuilder.append(functionNode.getName().getKey());
				serializeArgs(functionNode, stringBuilder, 0);
				break;
			case ABS: // no special handling for || so that invalid input saving works
			default:
				generalFunction(functionNode, stringBuilder);
		}
	}

	/**
	 * In editor syntax (the default) a piecewise function lists the expression and the condition
	 * of each case in turn, which can be parsed back by the editor without loss even while zones
	 * are still empty. Without templates it is written in plain GeoGebra syntax instead.
	 * In both forms the empty condition of the final case is left out.
	 */
	private void serializePiecewise(FunctionNode piecewise, StringBuilder stringBuilder) {
		maybeInsertTimes(piecewise, stringBuilder);
		int caseCount = PiecewiseHelper.getCaseCount(piecewise);
		boolean hasLastCondition =
				PiecewiseHelper.getCondition(piecewise, caseCount - 1).size() > 0;
		if (!useTemplates && caseCount == 1 && !hasLastCondition) {
			stringBuilder.append('(');
			serialize(PiecewiseHelper.getExpression(piecewise, 0), stringBuilder);
			stringBuilder.append(')');
			return;
		}
		stringBuilder.append(useTemplates ? Tag.PIECEWISE.getKey() : "If").append('(');
		for (int i = 0; i < caseCount; i++) {
			SequenceNode expression = PiecewiseHelper.getExpression(piecewise, i);
			SequenceNode condition = PiecewiseHelper.getCondition(piecewise, i);
			if (i == caseCount - 1 && !hasLastCondition) {
				serialize(expression, stringBuilder);
			} else {
				// the editor syntax starts with the expression, the If command with the condition
				serialize(useTemplates ? expression : condition, stringBuilder);
				stringBuilder.append(',');
				serialize(useTemplates ? condition : expression, stringBuilder);
			}
			if (i < caseCount - 1) {
				stringBuilder.append(',');
			}
		}
		stringBuilder.append(')');
	}

	private void appendSingleArg(
			String name, FunctionNode functionNode, StringBuilder stringBuilder, int i) {
		maybeInsertTimes(functionNode, stringBuilder);
		stringBuilder.append(name);
		stringBuilder.append("(");
		serialize(functionNode.getChild(i), stringBuilder);
		stringBuilder.append(')');
	}

	private void generalFunction(FunctionNode functionNode, StringBuilder stringBuilder) {
		maybeInsertTimes(functionNode, stringBuilder);
		stringBuilder.append(functionNode.getName().getKey());
		serializeArgs(functionNode, stringBuilder, 0);
	}

	private void serializeArgs(FunctionNode functionNode, StringBuilder stringBuilder, int offset) {
		stringBuilder.append(functionNode.getOpeningBracket());
		for (int i = offset; i < functionNode.size(); i++) {
			if (functionNode.getChild(i) != null) {
				serialize(functionNode.getChild(i), stringBuilder);
				stringBuilder.append(',');
			}
		}
		if (functionNode.size() > offset) {
			stringBuilder.deleteCharAt(stringBuilder.length() - 1);
		}
		stringBuilder.append(functionNode.getClosingBracket());
	}

	private static void maybeInsertTimes(FunctionNode functionNode, StringBuilder stringBuilder) {
		InternalNode internalNode = functionNode.getParent();
		if (internalNode != null && functionNode.getParentIndex() > 0) {
			Node node = internalNode.getChild(functionNode.getParentIndex() - 1);
			if (node instanceof CharacterNode characterNode) {
				if (!characterNode.isWordBreak()) {
					stringBuilder.append(" ");
				}
			}
			if (node != null && node.hasTag(Tag.SUBSCRIPT)) {
				stringBuilder.append(" ");
			}
		}
	}

	@Override
	void serialize(ArrayNode arrayNode, StringBuilder stringBuilder) {
		char openKey = arrayNode.getOpenDelimiter().getCharacter();
		String open;
		String close;
		String field = arrayNode.getFieldDelimiter().getCharacter() + "";
		String row = arrayNode.getRowDelimiter().getCharacter() + "";
		if (Unicode.LFLOOR == openKey) {
			open = "floor(";
			close = ")";
		} else if (Unicode.LCEIL == openKey) {
			open = "ceil(";
			close = ")";
		} else if ('[' == openKey) {
			open = leftBracket;
			close = rightBracket;
		} else {
			open = openKey + "";
			close = arrayNode.getCloseDelimiter().getCharacter() + "";
		}
		if (arrayNode.isMatrix()) {
			stringBuilder.append(open);
		}
		for (int i = 0; i < arrayNode.getRows(); i++) {
			stringBuilder.append(open);
			for (int j = 0; j < arrayNode.getColumns(); j++) {
				serialize(arrayNode.getChild(i, j), stringBuilder);
				stringBuilder.append(field);
			}
			stringBuilder.deleteCharAt(stringBuilder.length() - field.length());
			stringBuilder.append(close);
			stringBuilder.append(row);
		}
		stringBuilder.deleteCharAt(stringBuilder.length() - row.length());
		if (arrayNode.isMatrix()) {
			stringBuilder.append(close);
		}
	}

	@Override
	void serialize(CharPlaceholderNode placeholder, StringBuilder sb) {
		if (showPlaceholderAsQuestionmark) {
			sb.append('?');
		}
	}

	@Override
	protected void serialize(SequenceNode mathSequence, StringBuilder stringBuilder) {
		if (mathSequence == null) {
			return;
		}

		// print empty fraction as ?/?, but ignore empty scripts and allow sin()
		if (mathSequence.size() == 0
				&& showPlaceholderAsQuestionmark
				&& (isMatrixEntry(mathSequence) || mathSequence.getParent() == null)) {
			stringBuilder.append('?');
		}

		for (Node arg : mathSequence) {
			if (skipTrailingOperator
					&& arg == mathSequence.getChild(mathSequence.size() - 1)
					&& arg instanceof CharacterNode character
					&& "+-*".contains(character.getUnicodeString())
					&& !isQuoted(mathSequence)) {
				continue;
			}
			serialize(arg, stringBuilder);
		}
	}

	private boolean isQuoted(@NonNull SequenceNode sequence) {
		InternalNode parent = sequence.getParent();
		while (parent != null) {
			if (parent instanceof ArrayNode array && array.getOpenDelimiter().getCharacter() == '"') {
				return true;
			}
			parent = parent.getParent();
		}
		return false;
	}

	private boolean isMatrixEntry(SequenceNode mathSequence) {
		return mathSequence.getParent() instanceof ArrayNode
				&& mathSequence.getParent().size() > 1;
	}

	/**
	 * @param formula original formula
	 * @return formula after stringify + parse
	 */
	public static Formula reparse(Formula formula, EditorFeatures editorFeatures) {
		Parser parser = new Parser(formula.getCatalog());
		Formula formula1 = null;
		try {
			formula1 = parser.parse(serialize(formula.getRootNode(), editorFeatures));

		} catch (ParseException e) {
			FactoryProvider.getInstance().debug(e);
		}
		return formula1 == null ? formula : formula1;
	}

	/**
	 * Serialize both [] and () as ()
	 */
	public void forceRoundBrackets() {
		this.leftBracket = "(";
		this.rightBracket = ")";
	}

	public void setComma(String comma) {
		this.comma = comma;
	}

	/**
	 * @param formula formula; may or may not be a matrix
	 * @return serialized matrix entries or [] if not a matrix
	 */
	public String[] serializeMatrixEntries(Formula formula) {
		if (formula.getRootNode().isProtected()
				&& formula.getRootNode().getChild(0) instanceof ArrayNode) {
			ArrayNode root = (ArrayNode) formula.getRootNode().getChild(0);
			if (root.isMatrix()) {
				String[] parts = new String[root.size()];
				StringBuilder sb = new StringBuilder();
				for (int i = 0; i < root.size(); i++) {
					sb.setLength(0);
					serialize(root.getChild(i), sb);
					parts[i] = sb.toString();
				}
				return parts;
			}
		}
		return new String[0];
	}

	/**
	 * @param stringBuilder StringBuilder
	 * @param functionNode MathFunction
	 * @return True if a mixed number was built
	 */
	@Override
	public boolean buildMixedNumber(StringBuilder stringBuilder, FunctionNode functionNode) {
		// Check if a valid mixed number can be created (e.g.: no 'x')
		if ((editorFeatures != null && !editorFeatures.areMixedNumbersEnabled())
				|| isMixedNumber(stringBuilder) < 0
				|| !isValidMixedNumber(functionNode)) {
			return false;
		}

		stringBuilder.insert(isMixedNumber(stringBuilder), "(");
		if (stringBuilder.charAt(stringBuilder.length() - 1) != Unicode.INVISIBLE_PLUS) {
			stringBuilder.append(Unicode.INVISIBLE_PLUS);
		}
		stringBuilder.append("(");
		serialize(functionNode.getChild(0), stringBuilder);
		stringBuilder.append(")/(");
		serialize(functionNode.getChild(1), stringBuilder);
		stringBuilder.append("))");
		return true;
	}

	public void setShowPlaceholderAsQuestionmark(boolean showPlaceholderAsQuestionmark) {
		this.showPlaceholderAsQuestionmark = showPlaceholderAsQuestionmark;
	}

	public void setUseTemplates(boolean b) {
		this.useTemplates = b;
	}
}
