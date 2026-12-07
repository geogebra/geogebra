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

package org.geogebra.editor.share.controller;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.geogebra.editor.share.catalog.ArrayTemplate;
import org.geogebra.editor.share.catalog.CharacterTemplate;
import org.geogebra.editor.share.catalog.FunctionTemplate;
import org.geogebra.editor.share.catalog.FunctionTemplateFactory;
import org.geogebra.editor.share.catalog.Tag;
import org.geogebra.editor.share.catalog.TemplateCatalog;
import org.geogebra.editor.share.editor.CommandSyntaxLookup;
import org.geogebra.editor.share.editor.EditorFeatures;
import org.geogebra.editor.share.editor.MathField;
import org.geogebra.editor.share.editor.SyntaxAdapter;
import org.geogebra.editor.share.tree.ArrayNode;
import org.geogebra.editor.share.tree.CharPlaceholderNode;
import org.geogebra.editor.share.tree.CharacterNode;
import org.geogebra.editor.share.tree.FunctionNode;
import org.geogebra.editor.share.tree.InternalNode;
import org.geogebra.editor.share.tree.Node;
import org.geogebra.editor.share.tree.PlaceholderNode;
import org.geogebra.editor.share.tree.SequenceNode;
import org.geogebra.editor.share.util.CommandParser;
import org.geogebra.editor.share.util.IntegralHelper;
import org.geogebra.editor.share.util.IntegralHelper.IntegralForm;
import org.geogebra.editor.share.util.JavaKeyCodes;
import org.geogebra.editor.share.util.PiecewiseHelper;
import org.geogebra.editor.share.util.SumProductHelper;
import org.geogebra.editor.share.util.TemplateCommands;
import org.geogebra.editor.share.util.Unicode;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.google.j2objc.annotations.Weak;

public class InputController {

	public static final char FUNCTION_OPEN_KEY = '('; // probably universal
	public static final char FUNCTION_CLOSE_KEY = ')';
	public static final char DELIMITER_KEY = ';';
	private static final String[] SUFFIX_REPLACEABLE_FUNCTIONS = {"abs", "sqrt"};
	private static final List<Character> ignoreChars = Arrays.asList('{', '}');
	private final TemplateCatalog catalog;

	@Weak
	private MathField mathField;

	private boolean plainTextMode = false;
	private @Nullable SyntaxAdapter syntaxAdapter;
	private @Nullable CommandSyntaxLookup commandSyntaxLookup;
	private @Nullable EditorFeatures editorFeatures;
	private boolean useSimpleScripts = true;
	private boolean allowAbs = true;
	private boolean allowSpaceReplacement = true;

	/**
	 * @param catalog model
	 */
	public InputController(TemplateCatalog catalog) {
		this.catalog = catalog;
	}

	public MathField getMathField() {
		return mathField;
	}

	public void setMathField(MathField mathField) {
		this.mathField = mathField;
	}

	public boolean getPlainTextMode() {
		return plainTextMode;
	}

	public void setPlainTextMode(boolean plainTextMode) {
		this.plainTextMode = plainTextMode;
	}

	public void setSyntaxAdapter(@Nullable SyntaxAdapter syntaxAdapter) {
		this.syntaxAdapter = syntaxAdapter;
	}

	/**
	 * @param commandSyntaxLookup lookup for resolving localized command names and syntaxes
	 */
	public void setCommandSyntaxLookup(@Nullable CommandSyntaxLookup commandSyntaxLookup) {
		this.commandSyntaxLookup = commandSyntaxLookup;
	}

	public void setUseSimpleScripts(boolean useSimpleScripts) {
		this.useSimpleScripts = useSimpleScripts;
	}

	public void setAllowAbs(boolean allowAbs) {
		this.allowAbs = allowAbs;
	}

	public void setAllowSpaceReplacement(boolean allowSpaceReplacement) {
		this.allowSpaceReplacement = allowSpaceReplacement;
	}

	private static String getLetter(Node node) throws Exception {
		if (!(node instanceof CharacterNode character)) {
			throw new Exception("Node is not a character");
		}

		if (!character.isCharacter() || !character.isLetter()) {
			throw new Exception("Node is not a character");
		}

		return character.getUnicodeString();
	}

	/**
	 * Insert array.
	 * @param editorState editor state
	 * @param size array size
	 * @param arrayOpenKey array type
	 * @param reverse whether to insert it left of the cursor
	 * @return array
	 */
	private ArrayNode newArray(
			EditorState editorState, int size, char arrayOpenKey, boolean reverse) {
		moveCursorOutOfFunctionName(editorState);
		SequenceNode currentField = editorState.getCurrentNode();
		int currentOffset = editorState.getCurrentOffset();
		ArrayTemplate arrayTemplate = catalog.getArray(arrayOpenKey);
		ArrayNode array = new ArrayNode(arrayTemplate, size);
		int cutPosition =
				reverse ? findBackwardCutPosition(currentField, currentOffset) : currentOffset;
		ArrayList<Node> removed = reverse
				? cut(currentField, cutPosition, currentOffset - 1, editorState, array, true)
				: cut(currentField, cutPosition, -1, editorState, array, true);

		// add sequence
		SequenceNode field = new SequenceNode();
		array.setChild(0, field);
		insertReverse(field, -1, removed);
		for (int i = 1; i < size; i++) {
			// add sequence
			array.setChild(i, new SequenceNode());
		}
		editorState.resetSelection();
		// set current
		if (reverse) {
			editorState.setCurrentNode(currentField);
			editorState.setCurrentOffset(cutPosition + 1);
		} else {
			editorState.setCurrentNode(field);
			editorState.setCurrentOffset(0);
		}
		return array;
	}

	private static int findBackwardCutPosition(SequenceNode sequence, int position) {
		for (int index = position; index > 0; index--) {
			Node node = sequence.getChild(index - 1);
			if (node instanceof CharacterNode character) {
				if (character.isUnicode('=') || character.isFieldSeparator()) {
					return index;
				}
			}
		}

		return 0;
	}

	private static void moveCursorOutOfFunctionName(EditorState editorState) {
		SequenceNode currentField = editorState.getCurrentNode();
		if (currentField.getParent() != null
				&& currentField.getParent().hasTag(Tag.APPLY)
				&& currentField.getParentIndex() == 0
				&& editorState.getCurrentOffset() == 0) {
			InternalNode function = currentField.getParent();
			if (function.getParent() instanceof SequenceNode) {
				editorState.setCurrentNode((SequenceNode) function.getParent());
				editorState.setCurrentOffset(function.getParentIndex());
			}
		}
	}

	/**
	 * Insert matrix.
	 */
	public void newMatrix(EditorState editorState, int columns, int rows) {
		SequenceNode currentField = editorState.getCurrentNode();
		int currentOffset = editorState.getCurrentOffset();
		ArrayTemplate arrayTemplate = catalog.getMatrix();
		ArrayNode matrix = new ArrayNode(arrayTemplate, columns, rows);
		currentField.addChild(currentOffset, matrix);

		// add sequence
		SequenceNode field = new SequenceNode();
		matrix.setChild(0, field);

		for (int i = 1; i < matrix.size(); i++) {
			// add sequence
			matrix.setChild(i, new SequenceNode());
		}

		// set current
		editorState.setCurrentNode(field);
		editorState.setCurrentOffset(0);
	}

	/**
	 * Insert braces (), [], {}, "".
	 * @param editorState editor state
	 * @param ch opening bracket character
	 */
	public void newBraces(EditorState editorState, char ch) {
		if (editorState.hasSelection()) {
			editorState.cursorToSelectionStart();
		}

		FunctionPower power = getFunctionPower(editorState);

		newBraces(editorState, power, ch);
	}

	private static FunctionPower getFunctionPower(EditorState editorState) {
		FunctionPower power = new FunctionPower();
		int initialOffset = editorState.getCurrentOffsetOrSelection();
		for (int i = 0; i < 2; i++) {
			Node last = editorState.getCurrentNode().getChild(initialOffset - 1);
			FunctionNode script = FunctionNode.isScript(last) ? (FunctionNode) last : null;
			if (script != null) {
				initialOffset--;
				if (script.hasTag(Tag.SUPERSCRIPT) && power.script == null) {
					power.script = script;
				} else if (power.subscript == null) {
					power.subscript = script;
				} else {
					// two superscripts => invalid function
					power.name = "";
					return power;
				}
			} else {
				break;
			}
		}
		power.name = ArgumentHelper.readCharacters(editorState, initialOffset);
		return power;
	}

	private void newBraces(EditorState editorState, FunctionPower power, char ch) {
		String name = power.name;
		for (String suffix : SUFFIX_REPLACEABLE_FUNCTIONS) {
			if (name.endsWith(suffix)) {
				name = suffix;
			}
		}
		Tag tag = Tag.lookup(name);

		if (tag == Tag.MATRIX) {
			removeFunctionsScripts(power, editorState);
			delCharacters(editorState, name.length());
			newMatrix(editorState, 1, 1);
			return;
		}

		Tag integralTag = Tag.lookup(getTemplateCommand(name));
		if (ch == FUNCTION_OPEN_KEY && integralTag != null) {
			removeFunctionsScripts(power, editorState);
			delCharacters(editorState, name.length());
			insertFunction(
					editorState,
					IntegralHelper.create(catalog, integralTag, IntegralForm.INTEGRAND_ONLY),
					IntegralHelper.INTEGRAND);
			return;
		}

		if (ch == FUNCTION_OPEN_KEY && tag != null) {
			removeFunctionsScripts(power, editorState);
			delCharacters(editorState, name.length());
			newFunction(editorState, name, false, power.script, power.subscript);
		} else if ((ch == FUNCTION_OPEN_KEY || ch == '[') && catalog.isFunction(name)) {
			removeFunctionsScripts(power, editorState);
			delCharacters(editorState, name.length());
			newFunction(editorState, name, ch == '[', power.script, power.subscript);

		} else {
			int index = editorState.getCurrentOffsetOrSelection();
			Node firstSelection = editorState.getCurrentNode().getChild(index);

			if (firstSelection instanceof PlaceholderNode) {
				editorState.getCurrentNode().removeChild(index);
				ArrayTemplate arrayTemplate = catalog.getArray(ch);
				ArrayNode array = new ArrayNode(arrayTemplate, 1);
				SequenceNode seq = new SequenceNode();
				array.setChild(0, seq);
				editorState.getCurrentNode().addChild(index, array);
				editorState.resetSelection();
				editorState.setCurrentNode(seq);
				editorState.setCurrentOffset(0);
				return;
			}

			// TODO brace type
			newArray(editorState, 1, ch, false);
		}
	}

	private void removeFunctionsScripts(FunctionPower power, EditorState editorState) {
		if (power.script != null) {
			deleteSingleArg(editorState);
		}
		if (power.subscript != null) {
			deleteSingleArg(editorState);
		}
	}

	/**
	 * Insert function by name.
	 * @param name function
	 */
	public void newFunction(EditorState editorState, String name) {
		newFunction(editorState, name, false, null, null);
	}

	/**
	 * Insert a command template from autocomplete input.
	 * @param editorState editor state
	 * @param commandString full command syntax
	 * @return whether a command template was inserted
	 */
	public boolean insertCommand(EditorState editorState, String commandString) {
		List<String> splitCommand = CommandParser.parseCommand(commandString);
		String commandName = splitCommand.get(0);
		List<String> commandArguments = splitCommand.subList(1, splitCommand.size());
		Tag sumOrProductTag = SumProductHelper.getTag(getTemplateCommand(commandName));
		if (sumOrProductTag != null && (commandArguments.isEmpty() || commandArguments.size() == 4)) {
			removeSyntaxPlaceholderAtCursor(editorState);
			int targetIndex = editorState.getSelectionEnd() != null
					? SumProductHelper.EXPRESSION
					: SumProductHelper.START_VALUE;
			insertFunction(editorState, SumProductHelper.create(catalog, sumOrProductTag), targetIndex);
			return true;
		}
		Tag integralTag = Tag.lookup(getTemplateCommand(commandName));
		IntegralForm integralForm =
				getInlineIntegralForm(integralTag, commandArguments.size(), commandString);
		if (integralForm != null) {
			removeSyntaxPlaceholderAtCursor(editorState);
			FunctionNode integral =
					IntegralHelper.create(editorState.getCatalog(), integralTag, integralForm);
			boolean hasPlaceholders = commandString.indexOf('<') >= 0;
			if (integralForm == IntegralForm.INTEGRAND_VARIABLE && hasPlaceholders) {
				integral.setIntegralAutoDefaultVariable(true);
			}
			insertFunction(editorState, integral, IntegralHelper.INTEGRAND);
			return true;
		}
		if (!FunctionTemplateFactory.isAcceptable(commandName)) {
			return false;
		}
		removeSyntaxPlaceholderAtCursor(editorState);
		FunctionNode command = buildCustomFunction(commandName, false, null, null);
		initArguments(command, 1);
		insertFunction(editorState, command, 1);
		PlaceholderController.insertPlaceholders(editorState, commandArguments, commandName);
		return true;
	}

	private IntegralForm getInlineIntegralForm(
			Tag integralTag, int argumentCount, String commandString) {
		if (integralTag == null) {
			return null;
		}
		if (argumentCount == 0) {
			return IntegralForm.INTEGRAND_ONLY;
		}
		if (commandSyntaxLookup == null) {
			return null;
		}

		IntegralForm integralForm = commandSyntaxLookup.getIntegralForm(integralTag, commandString);
		return IntegralHelper.isInline(integralForm) ? integralForm : null;
	}

	/**
	 * Insert a piecewise function template with empty cases and move the cursor to the
	 * expression of its first case. Selected content becomes that expression.
	 * @param editorState editor state
	 */
	public void newPiecewise(EditorState editorState) {
		insertFunction(
				editorState, PiecewiseHelper.create(catalog, PiecewiseHelper.DEFAULT_CASE_COUNT), 0);
	}

	private void insertFunction(EditorState editorState, FunctionNode function, int targetIndex) {
		SequenceNode currentField = editorState.getCurrentNode();
		int currentOffset = editorState.getCurrentOffset();
		if (editorState.getSelectionEnd() != null) {
			ArrayList<Node> removed = cut(currentField, currentOffset, -1, editorState, function, true);
			SequenceNode targetField = function.getChild(targetIndex);
			insertReverse(targetField, -1, removed);
			editorState.resetSelection();
			editorState.setCurrentNode(targetField);
			editorState.setCurrentOffset(targetField.size());
		} else {
			currentField.addChild(currentOffset, function);
			editorState.setCurrentNode(function.getChild(targetIndex));
			editorState.setCurrentOffset(0);
		}
	}

	/**
	 * Insert function by name.
	 * @param name function
	 */
	public void newFunction(
			EditorState editorState,
			String name,
			boolean square,
			FunctionNode exponent,
			FunctionNode subscript) {
		SequenceNode currentField = editorState.getCurrentNode();
		int currentOffset = editorState.getCurrentOffset();
		// add extra braces for sqrt, nthroot and fraction
		if ("^".equals(name) && currentOffset > 0 && editorState.getSelectionEnd() == null) {
			if (currentField.getChild(currentOffset - 1) instanceof FunctionNode function) {
				if (Tag.SQRT == function.getName()
						|| Tag.CBRT == function.getName()
						|| Tag.NROOT == function.getName()
						|| Tag.FRAC == function.getName()) {

					currentField.deleteChild(currentOffset - 1);
					// add braces
					ArrayNode array = new ArrayNode(catalog.getArray(Tag.REGULAR), 1);
					currentField.addChild(currentOffset - 1, array);
					// add sequence
					SequenceNode field = new SequenceNode();
					array.setChild(0, field);
					field.addChild(0, function);
				}
			}
		}

		// add function
		FunctionNode function;
		Tag tag = Tag.lookup(name);
		final boolean hasSelection = editorState.getSelectionEnd() != null;
		int offset = 0;
		if (tag == Tag.LOG && subscript != null) {
			if (exponent == null) {
				function = buildLog(subscript);
				offset = 1;
			} else {
				function = buildLog(subscript, exponent);
				offset = 2;
			}
		} else if (tag != null && exponent == null && subscript == null) {
			FunctionTemplate functionTemplate = catalog.getGeneral(tag);
			function = new FunctionNode(functionTemplate);
		} else {
			offset = 1;
			tag = null; // reset tag if exponent was found
			function = buildCustomFunction(name, square, exponent, subscript);
		}
		boolean builtin = tag != null;
		// add sequences
		initArguments(function, offset);

		// pass characters for fraction, factorial, and mixed number only
		if (tag == Tag.FRAC) {
			if (hasSelection) {
				ArrayList<Node> removed = cut(currentField, currentOffset, -1, editorState, function, true);
				SequenceNode field = new SequenceNode();
				function.setChild(0, field);
				insertReverse(field, -1, removed);
				editorState.resetSelection();
				editorState.setCurrentNode(function.getChild(1));
				editorState.setCurrentOffset(0);
				return;
			}
			ArgumentHelper.passArgument(editorState, function);
		} else if (tag == Tag.SUPERSCRIPT) {
			if (hasSelection) {
				ArrayNode array = this.newArray(editorState, 1, '(', false);
				editorState.setCurrentNode((SequenceNode) array.getParent());
				editorState.resetSelection();
				editorState.setCurrentOffset(array.getParentIndex() + 1);
				newFunction(editorState, name, square, null, null);
				return;
			}
		} else {
			if (hasSelection || !builtin) {
				ArrayList<Node> removed = cut(currentField, currentOffset, -1, editorState, function, true);
				SequenceNode field = new SequenceNode();
				function.setChild(offset, field);
				insertReverse(field, -1, removed);
				editorState.resetSelection();
				editorState.setCurrentNode(field);
				editorState.setCurrentOffset(hasSelection ? field.size() : function.getInitialIndex());
				// editorState.incCurrentOffset();
				return;
			}
		}
		currentOffset = editorState.getCurrentOffset();
		currentField.addChild(currentOffset, function);
		int select = function.getInitialIndex();
		if (function.hasChildren()) {
			// set current sequence
			CursorController.firstField(
					editorState, function.getChild(select), CursorController.Traversal.NAVIGABLE_FIELDS);
			editorState.setCurrentOffset(editorState.getCurrentNode().size());
		} else {
			editorState.incCurrentOffset();
		}
	}

	private void initArguments(FunctionNode function, int offset) {
		for (int i = offset; i < function.size(); i++) {
			SequenceNode field = new SequenceNode();
			function.setChild(i, field);
		}
	}

	private FunctionNode buildLog(FunctionNode subscript) {
		FunctionTemplate functionTemplate = catalog.getGeneral(Tag.LOG);
		FunctionNode function = new FunctionNode(functionTemplate);
		function.setChild(0, subscript.getChild(0));
		return function;
	}

	private FunctionNode buildLog(FunctionNode subscript, FunctionNode exponent) {
		FunctionTemplate functionTemplate = catalog.getGeneral(Tag.LOG_POWER);
		FunctionNode function = new FunctionNode(functionTemplate);
		function.setChild(0, subscript.getChild(0));
		function.setChild(1, exponent.getChild(0));
		return function;
	}

	private FunctionNode buildCustomFunction(
			String name, boolean square, Node exponent, Node subscript) {
		FunctionTemplate template = catalog.getFunction(name, square);
		SequenceNode nameS = new SequenceNode();
		for (int i = 0; i < name.length(); i++) {
			nameS.append(catalog.getCharacter(name.charAt(i) + ""));
		}
		if (subscript != null) {
			nameS.addChild(subscript);
		}
		if (exponent != null) {
			nameS.addChild(exponent);
		}
		FunctionNode function = new FunctionNode(template);
		function.setChild(0, nameS);
		return function;
	}

	/**
	 * @param editorState current state
	 * @param scriptTag SUBSCRIPT or SUPERSCRIPT
	 */
	public void newScript(EditorState editorState, Tag scriptTag) {
		SequenceNode currentField = editorState.getCurrentNode();
		if (currentField.size() == 0
				&& currentField.getParent() instanceof FunctionNode
				&& Tag.SUPERSCRIPT == ((FunctionNode) currentField.getParent()).getName()
				&& Tag.SUPERSCRIPT == scriptTag) {
			return;
		}
		int currentOffset = editorState.getCurrentOffset();

		int offset = currentOffset;
		while (offset > 0 && currentField.getChild(offset - 1) instanceof FunctionNode function) {

			if (scriptTag == function.getName()) {
				editorState.setCurrentNode(function.getChild(0));
				editorState.setCurrentOffset(function.getChild(0).size());
				return;
			}
			if (Tag.SUPERSCRIPT != function.getName() && Tag.SUBSCRIPT != function.getName()) {
				break;
			}
			offset--;
		}
		offset = currentOffset;
		while (offset < currentField.size()
				&& currentField.getChild(offset) instanceof FunctionNode function) {

			if (scriptTag == function.getName()) {
				editorState.setCurrentNode(function.getChild(0));
				editorState.setCurrentOffset(0);
				return;
			}
			if (Tag.SUPERSCRIPT != function.getName() && Tag.SUBSCRIPT != function.getName()) {
				break;
			}
			offset++;
		}
		if (currentOffset > 0
				&& currentField.getChild(currentOffset - 1) instanceof FunctionNode function) {
			if (Tag.SUPERSCRIPT == function.getName() && Tag.SUBSCRIPT == scriptTag) {
				currentOffset--;
			}
		}
		if (currentOffset < currentField.size()
				&& currentField.getChild(currentOffset) instanceof FunctionNode function) {
			if (Tag.SUBSCRIPT == function.getName() && Tag.SUPERSCRIPT == scriptTag) {
				currentOffset++;
			}
		}
		editorState.setCurrentOffset(currentOffset);
		newFunction(editorState, scriptTag.getKey());
	}

	/**
	 * Insert operator.
	 */
	public void newOperator(EditorState editorState, char op) {
		CharacterTemplate template = catalog.getOperator("" + op);
		newCharacter(editorState, template);
	}

	/**
	 * Insert symbol.
	 * @param editorState state
	 * @param sy char
	 */
	public void newSymbol(EditorState editorState, char sy) {
		CharacterTemplate template = catalog.getSymbol("" + sy);
		newCharacter(editorState, template);
	}

	/**
	 * Insert character.
	 * @param editorState state
	 * @param ch char
	 */
	public void newCharacter(EditorState editorState, char ch) {
		CharacterTemplate template = catalog.getCharacter("" + ch);
		newCharacter(editorState, template);
	}

	/**
	 * Insert character.
	 * @param editorState current state
	 * @param template character template
	 */
	public void newCharacter(EditorState editorState, CharacterTemplate template) {
		int currentOffset = editorState.getCurrentOffset();
		if (editorState.getCurrentNode().getParent() instanceof FunctionNode integral
				&& IntegralHelper.isIntegral(integral)
				&& editorState.getCurrentNode().getParentIndex() == IntegralHelper.VARIABLE) {
			integral.setIntegralAutoDefaultVariable(false);
		}
		Node last = editorState.getCurrentNode().getChild(currentOffset - 1);
		StringBuilder suffix = new StringBuilder(template.getUnicodeString());

		while (last instanceof CharacterNode) {
			suffix.append(last);
			if (!catalog.isReverseSuffix(suffix.toString())) {
				suffix.setLength(suffix.length() - 1);
				break;
			}
			currentOffset--;
			last = editorState.getCurrentNode().getChild(currentOffset - 1);
		}

		CharacterTemplate merge = catalog.merge(suffix.reverse().toString());
		if (merge != null) {
			for (int i = 0; i < suffix.length() - 1; i++) {
				editorState.getCurrentNode().deleteChild(currentOffset);
			}
			editorState.setCurrentOffset(currentOffset);
			editorState.addArgument(merge);
			return;
		}
		if (syntaxAdapter != null) {
			FunctionPower function = getFunctionPower(editorState);
			char unicode = template.getUnicode();
			if (unicode == ' ' && syntaxAdapter.isFunction(function.name)) {
				newBraces(editorState, function, '(');
				return;
			}

			if (catalog.isForceBracketAfterFunction() && shouldAddBrackets(function, unicode)) {
				newBraces(editorState, function, '(');

				if (unicode == ' ') {
					return;
				}
			}
		}

		editorState.addArgument(template);
	}

	private boolean shouldAddBrackets(FunctionPower function, char unicode) {
		if (unicode == '^'
				|| unicode == '_'
				|| isAbsDelimiter(unicode)
				|| Unicode.isSuperscriptDigit(unicode)
				|| unicode == Unicode.SUPERSCRIPT_MINUS) {
			return false;
		}

		return endsInFunction(function.name) && !endsInFunction(function.name + unicode);
	}

	private boolean endsInFunction(String name) {
		int start = name.length() - 1;

		while (start >= 0) {
			if (syntaxAdapter != null && syntaxAdapter.isFunction(name.substring(start))) {
				return true;
			}

			start--;
		}

		return false;
	}

	/**
	 * Insert field.
	 * @param editorState current state
	 * @param ch bracket
	 */
	private void endField(EditorState editorState, char ch) {
		SequenceNode currentField = editorState.getCurrentNode();
		int currentOffset = editorState.getCurrentOffset();
		// first array specific ...
		if (currentField.getParent() instanceof ArrayNode parent) {

			// if ',' typed within 1DArray or Vector ... add new field
			if (ch == parent.getFieldDelimiter().getCharacter()
					&& (parent.is1DArray() || parent.isVector())) {

				int index = currentField.getParentIndex();
				SequenceNode field = new SequenceNode();
				parent.addChild(index + 1, field);
				while (currentField.size() > currentOffset) {
					Node node = currentField.getChild(currentOffset);
					currentField.deleteChild(currentOffset);
					field.addChild(field.size(), node);
				}
				currentField = field;
				currentOffset = 0;

				// if ',' typed at the end of intermediate field of 2DArray or
				// Matrix ... move to next field
			} else if (ch == parent.getFieldDelimiter().getCharacter()
					&& currentOffset == currentField.size()
					&& parent.size() > currentField.getParentIndex() + 1
					&& (currentField.getParentIndex() + 1) % parent.getColumns() != 0) {

				currentField = parent.getChild(currentField.getParentIndex() + 1);
				currentOffset = 0;

				// if ';' typed at the end of last field ... add new row
			} else if (ch == parent.getRowDelimiter().getCharacter()
					&& currentOffset == currentField.size()
					&& parent.size() == currentField.getParentIndex() + 1) {

				parent.addRow();
				currentField = parent.getChild(parent.size() - parent.getColumns());
				currentOffset = 0;

				// if ';' typed at the end of (not last) row ... move to next
				// field
			} else if (ch == parent.getRowDelimiter().getCharacter()
					&& currentOffset == currentField.size()
					&& (currentField.getParentIndex() + 1) % parent.getColumns() == 0) {

				currentField = parent.getChild(currentField.getParentIndex() + 1);
				currentOffset = 0;
			} else if (ch == parent.getCloseDelimiter().getCharacter() && !ArrayNode.isLocked(parent)) {
				// in non-protected containers when the closing key is pressed
				// move out of the container
				moveOutOfArray(currentField, currentOffset);
				currentOffset = parent.getParentIndex() + 1;
				currentField = (SequenceNode) parent.getParent();
			} else {
				// else just create a new array for the given closing key
				ArrayTemplate arrayTemplate = catalog.getArrayByCloseKey(ch);
				if (arrayTemplate != null) {
					newArray(editorState, 1, arrayTemplate.getOpenDelimiter().getCharacter(), true);
					return;
				}
			}

			// now functions, braces, apostrophes ...
		} else if (currentField.getParent() != null) {
			InternalNode parent = currentField.getParent();

			// typing a closing bracket can't move across piecewise functions, sums and products
			boolean hasClosingBracket =
					!PiecewiseHelper.isPiecewise(parent) && !SumProductHelper.isSumOrProduct(parent);

			if (currentOffset == currentField.size()
					&& hasClosingBracket
					&& parent instanceof FunctionNode node
					&& ch == node.getClosingBracket()
					&& parent.size() == currentField.getParentIndex() + 1) {

				currentOffset = parent.getParentIndex() + 1;
				currentField = (SequenceNode) parent.getParent();

				// if ')' typed at the end of last field of braces ... move
				// after closing character
			} else if (hasClosingBracket
					&& parent instanceof FunctionNode node
					&& ch == node.getClosingBracket()
					&& parent.size() == currentField.getParentIndex() + 1) {
				ArrayList<Node> removed = cut(currentField, currentOffset);
				insertReverse(parent.getParent(), parent.getParentIndex(), removed);

				currentOffset = parent.getParentIndex() + 1;
				currentField = (SequenceNode) parent.getParent();

				// if '|' typed at the end of an abs function
				// special case
			} else if (parent instanceof FunctionNode
					&& parent.hasTag(Tag.ABS)
					&& ch == '|'
					&& parent.size() == currentField.getParentIndex() + 1) {
				currentField = (SequenceNode) parent.getParent();
				currentOffset = parent.getParentIndex() + 1;
				checkReplaceAbs(parent, currentField);
			} else {
				if (ch == ',') {
					newCharacter(editorState, ch);
					// return so that the old current field and offset are not
					// set
					return;
				}
				if (ch == FUNCTION_CLOSE_KEY) {
					newArray(editorState, 1, '(', true);
					return;
				}
			}

			// topmost container last ...
		} else {
			if (ch == FUNCTION_CLOSE_KEY) {
				newArray(editorState, 1, '(', true);
				return;
			}
			// if ';' typed and at the top level ... insert delimiter char
			if (ch == DELIMITER_KEY || ch == ',') {
				newCharacter(editorState, ch);
				// return so that the old current field and offset are not set
				return;
				// update();
			}
		}
		editorState.setCurrentNode(currentField);
		editorState.setCurrentOffset(currentOffset);
	}

	private void checkReplaceAbs(InternalNode abs, SequenceNode parent) {
		if (abs.getChild(0) instanceof SequenceNode absArgument && absArgument.size() == 0) {
			int parentIndex = abs.getParentIndex();
			parent.removeChild(parentIndex);
			CharacterTemplate operator = catalog.getOperator(Unicode.OR + "");
			parent.addChild(parentIndex, new CharacterNode(operator));
		}
	}

	private void moveOutOfArray(SequenceNode currentField, int currentOffset) {
		Node parent = currentField.getParent();
		if (parent.getParent() instanceof SequenceNode) {
			int counter = 1;
			while (currentField.size() > currentOffset) {
				Node node = currentField.getChild(currentOffset);
				currentField.deleteChild(currentOffset);
				parent.getParent().addChild(parent.getParentIndex() + counter, node);
				counter++;
			}
		}
	}

	private static void insertReverse(InternalNode parent, int parentIndex, ArrayList<Node> removed) {
		for (int j = removed.size() - 1; j >= 0; j--) {
			Node o = removed.get(j);
			int idx = parentIndex + removed.size() - j;
			parent.addChild(idx, o);
		}
	}

	private static ArrayList<Node> cut(
			InternalNode currentField, int from, int to, EditorState st, Node array, boolean rec) {

		int end = to < 0 ? endToken(from, currentField) : to;
		int start = from;

		if (st.getCurrentNode() == currentField && st.getSelectionEnd() != null) {
			// the root is selected
			if (st.getSelectionEnd().getParent() == null && rec) {
				return cut((SequenceNode) st.getSelectionEnd(), 0, -1, st, array, false);
			}
			// deep selection, e.g. a fraction
			if (st.getSelectionEnd().getParent() != currentField && rec) {
				return cut(
						st.getSelectionEnd().getParent(),
						st.getSelectionStart().getParentIndex(),
						st.getSelectionEnd().getParentIndex(),
						st,
						array,
						false);
			}
			// simple case: a part of sequence is selected
			end = currentField.indexOf(st.getSelectionEnd());
			start = currentField.indexOf(st.getSelectionStart());
			if (end < 0 || start < 0) {
				end = currentField.size() - 1;
				start = 0;
			}
		}
		return currentField.replaceChildren(start, end, array);
	}

	private static int endToken(int from, InternalNode currentField) {
		for (int i = from; i < currentField.size(); i++) {
			if (currentField.isFieldSeparator(i)) {
				return i - 1;
			}
		}
		return currentField.size() - 1;
	}

	private static ArrayList<Node> cut(SequenceNode currentField, int currentOffset) {
		ArrayList<Node> removed = new ArrayList<>();

		for (int i = currentField.size() - 1; i >= currentOffset; i--) {
			removed.add(currentField.getChild(i));
			currentField.removeChild(i);
		}

		return removed;
	}

	/**
	 * Remove character left to the cursor.
	 * For grouping and function-application brackets, either deletion key targeting an
	 * opening bracket unwraps the pair and keeps the contents. Targeting a closing
	 * bracket only moves the caret across it, in the key's direction. Neither operation
	 * moves surrounding expressions into the brackets.
	 * Protected containers retain their boundaries.
	 * Multi-argument functions inside protected inputs also retain their brackets,
	 * since unwrapping would discard their argument separators.
	 * For point/vector templates containing user content, Delete before the template enters
	 * the first coordinate and Backspace after it enters the last. If all coordinates are
	 * empty or placeholders, either boundary keypress removes an unprotected template.
	 * Backspace at the first coordinate's start also removes only an empty template;
	 * otherwise it moves before the template without discarding any coordinates.
	 * Unprotected matrices can likewise be removed at their outer boundaries only when
	 * every cell is empty or a placeholder; populated matrices keep all cells.
	 * @param editorState current state
	 */
	public void bkspCharacter(EditorState editorState) {
		if (handleIntegralRemove(editorState, true)
				|| handleSumOrProductRemove(editorState, true)
				|| handlePiecewiseRemove(editorState, true)) {
			return;
		}
		int currentOffset = editorState.getCurrentOffsetOrSelection();
		if (currentOffset > 0) {
			Node prev = editorState.getCurrentNode().getChild(currentOffset - 1);
			// Crossing a closing bracket only enters the container; never absorb siblings.
			if (prev instanceof ArrayNode array) {
				if (!deleteTemplateIfEmpty(editorState, array)) {
					CursorController.prevCharacter(editorState);
				}
			} else if (prev instanceof FunctionNode node) {
				if (PiecewiseHelper.isPiecewise(node)) {
					removeOrEnterPiecewise(editorState, node, true);
					return;
				}
				if ((IntegralHelper.isIntegral(node) || SumProductHelper.isSumOrProduct(node))
						&& deleteIfAllFieldsEmpty(editorState, node)) {
					return;
				}
				if (IntegralHelper.isIntegral(node)) {
					moveToIntegralZone(editorState, node, IntegralHelper.VARIABLE, true);
					return;
				}
				if (SumProductHelper.isSumOrProduct(node)) {
					CursorController.moveToField(editorState, node, SumProductHelper.EXPRESSION, true);
					return;
				}
				bkspLastFunctionArg(node, editorState);
			} else {
				deleteSingleArg(editorState);
			}
		} else if (editorState.getCurrentNode().getParent() instanceof FunctionNode function
				&& isCoordinateTemplate(function.getName())
				&& editorState.getCurrentNode().getParentIndex() == 0) {
			// Keep all coordinates when crossing the opening boundary from inside.
			if (!deleteTemplateIfEmpty(editorState, function)) {
				CursorController.prevCharacter(editorState);
			}
		} else {
			// Remove an entirely unused matrix at its opening boundary.
			if (!(editorState.getCurrentNode().getParent() instanceof ArrayNode array
					&& editorState.getCurrentNode().getParentIndex() == 0
					&& deleteTemplateIfEmpty(editorState, array))) {
				RemoveContainer.withBackspace(editorState);
			}
		}
	}

	private void bkspLastFunctionArg(FunctionNode function, EditorState editorState) {
		if (deleteTemplateIfEmpty(editorState, function)) {
			return;
		}
		SequenceNode functionArg = function.getChild(function.size() - 1);
		// Built-in functions have a closing boundary too; crossing it must keep the argument.
		// Fractions and scripts retain their existing character-deletion behavior.
		if (hasClosingBoundary(function.getName())) {
			editorState.setCurrentNode(functionArg);
			editorState.setCurrentOffset(functionArg.size());
		} else if (isEqFunctionWithPlaceholders(function)) {
			deleteSingleArg(editorState);
		} else if (functionArg != null) {
			editorState.setCurrentNode(functionArg);
			functionArg.deleteChild(functionArg.size() - 1);
			editorState.setCurrentOffset(functionArg.size());
		} else {
			deleteSingleArg(editorState);
		}
	}

	/**
	 * Whether a function's final argument ends at a bracket or root boundary that
	 * deletion keys cross without changing its contents. Fractions and scripts do not.
	 * @param tag function type
	 * @return whether deletion at the closing boundary only moves the caret
	 */
	static boolean hasClosingBoundary(@NonNull Tag tag) {
		return tag == Tag.APPLY
				|| tag == Tag.APPLY_SQUARE
				|| tag == Tag.FLOOR
				|| tag == Tag.CEIL
				|| tag == Tag.ABS
				|| tag == Tag.SQRT
				|| tag == Tag.CBRT
				|| tag == Tag.NROOT
				|| tag == Tag.LOG
				|| tag == Tag.LOG_POWER
				|| isCoordinateTemplate(tag);
	}

	/**
	 * @param tag function type
	 * @return whether the function is a point or vector template with separate coordinate fields
	 */
	private static boolean isCoordinateTemplate(@NonNull Tag tag) {
		return tag == Tag.POINT || tag == Tag.POINT_AT || tag == Tag.VECTOR;
	}

	/**
	 * Remove a coordinate or matrix template only when no field contains user content.
	 * Syntax and character placeholders do not count as content; nested expressions do.
	 * @param editorState current state at a boundary of the template
	 * @param template possible coordinate or matrix template
	 * @return whether the empty, unprotected template was removed
	 */
	private boolean deleteTemplateIfEmpty(
			@NonNull EditorState editorState, @NonNull InternalNode template) {
		if (!(template instanceof FunctionNode function && isCoordinateTemplate(function.getName()))
				&& !(template instanceof ArrayNode array && array.isMatrix())) {
			return false;
		}
		if (editorState.getRootNode().isProtected()
				|| template.isProtected()
				|| !(template.getParent() instanceof SequenceNode parent)
				|| parent.isProtected()) {
			return false;
		}
		for (int i = 0; i < template.size(); i++) {
			for (Node child : (SequenceNode) template.getChild(i)) {
				if (!(child instanceof PlaceholderNode)) {
					return false;
				}
			}
		}
		editorState.setCurrentNode(parent);
		editorState.setCurrentOffset(template.getParentIndex() + 1);
		deleteSingleArg(editorState);
		return true;
	}

	private boolean isEqFunctionWithPlaceholders(FunctionNode function) {
		return function.getName() == Tag.DEF_INT
				|| function.getName() == Tag.SUM_EQ
				|| function.getName() == Tag.PROD_EQ
				|| function.getName() == Tag.LIM_EQ
				|| function.getName() == Tag.ATOMIC_POST
				|| function.getName() == Tag.ATOMIC_PRE
				|| function.getName() == Tag.RECURRING_DECIMAL;
	}

	private void deleteSingleArg(EditorState editorState) {
		int currentOffset = editorState.getCurrentOffsetOrSelection();
		SequenceNode currentField = editorState.getCurrentNode();
		if (currentField.isChildProtected(currentOffset - 1)) {
			return;
		}

		currentField.deleteChild(currentOffset - 1);
		editorState.decCurrentOffset();
		onDelete(editorState, currentField);
	}

	private void onDelete(EditorState editorState, SequenceNode currentField) {
		int currentOffset = editorState.getCurrentOffset();
		Node node = currentField.getChild(currentOffset);
		if (isFieldSeparatorInSequence(currentField) && isFieldSeparatorOrNull(node)) {
			addPlaceholderIfNeeded(currentField, currentOffset);
		}

		if (node instanceof FunctionNode functionNode) {
			RemoveContainer.fuseMathFunction(editorState, functionNode);
		}
	}

	static boolean isFieldSeparatorInSequence(SequenceNode sequence) {
		for (Node node : sequence) {
			if (node.isFieldSeparator()) {
				return true;
			}
		}

		return false;
	}

	private boolean isFieldSeparatorOrNull(Node node) {
		return node == null || node.isFieldSeparator();
	}

	private void addPlaceholderIfNeeded(SequenceNode currentField, int offset) {
		if (isFieldSeparatorOrNull(currentField.getChild(offset - 1))) {
			currentField.addChild(offset, new CharPlaceholderNode());
		}
	}

	/**
	 * Removes a syntax placeholder directly after or before the cursor, so that the input
	 * replaces the placeholder instead of being inserted next to it.
	 * @param editorState editor state
	 */
	private void removeSyntaxPlaceholderAtCursor(@NonNull EditorState editorState) {
		int currentOffset = editorState.getCurrentOffset();
		SequenceNode field = editorState.getCurrentNode();
		if (field.getChild(currentOffset) instanceof PlaceholderNode) {
			field.removeChild(currentOffset);
		} else if (field.getChild(currentOffset - 1) instanceof PlaceholderNode) {
			field.removeChild(currentOffset - 1);
			CursorController.prevCharacter(editorState);
		}
	}

	/**
	 * Delete a character to the right of the cursor
	 * @param editorState current state
	 */
	public void delCharacter(EditorState editorState) {
		if (handleIntegralRemove(editorState, false)
				|| handleSumOrProductRemove(editorState, false)
				|| handlePiecewiseRemove(editorState, false)) {
			return;
		}
		int currentOffset = editorState.getCurrentOffset();
		SequenceNode currentField = editorState.getCurrentNode();
		if (currentOffset < currentField.size()) {
			Node next = currentField.getChild(currentOffset);
			if (PiecewiseHelper.isPiecewise(next)) {
				removeOrEnterPiecewise(editorState, (FunctionNode) next, false);
				return;
			}
			if (next instanceof ArrayNode array && deleteTemplateIfEmpty(editorState, array)) {
				return;
			}
			if (next instanceof FunctionNode function && isCoordinateTemplate(function.getName())) {
				// Remove only unused templates; otherwise enter without discarding coordinates.
				if (!deleteTemplateIfEmpty(editorState, function)) {
					CursorController.nextCharacter(editorState);
				}
				return;
			}
			if ((IntegralHelper.isIntegral(next) || SumProductHelper.isSumOrProduct(next))
					&& deleteIfAllFieldsEmpty(editorState, (FunctionNode) next)) {
				return;
			}
			if (IntegralHelper.isIntegral(next)) {
				FunctionNode integral = (FunctionNode) next;
				moveToIntegralZone(
						editorState,
						integral,
						IntegralHelper.hasLimits(integral.getName())
								? IntegralHelper.UPPER_LIMIT
								: IntegralHelper.INTEGRAND,
						false);
				return;
			}
			if (SumProductHelper.isSumOrProduct(next)) {
				CursorController.moveToField(
						editorState, (FunctionNode) next, SumProductHelper.END_VALUE, false);
				return;
			}
			CursorController.nextCharacter(editorState);
			// A function name is text; an opening bracket unwraps the pair.
			if (next.hasTag(Tag.APPLY) || next.hasTag(Tag.APPLY_SQUARE)) {
				delCharacter(editorState);
			} else if (next instanceof ArrayNode) {
				RemoveContainer.withBackspace(editorState);
			} else {
				bkspCharacter(editorState);
			}
		} else {
			// At the closing boundary, only an entirely unused matrix may be removed.
			if (!(currentField.getParent() instanceof ArrayNode array
					&& currentField.getParentIndex() == array.size() - 1
					&& deleteTemplateIfEmpty(editorState, array))) {
				RemoveContainer.deleteContainer(editorState);
			}
		}
	}

	private boolean handleIntegralRemove(EditorState editorState, boolean backspace) {
		if (!(editorState.getCurrentNode().getParent() instanceof FunctionNode integral)
				|| !IntegralHelper.isIntegral(integral)) {
			return false;
		}
		if (deleteIfAllFieldsEmpty(editorState, integral)) {
			return true;
		}
		SequenceNode currentField = editorState.getCurrentNode();
		if (hasCharacterToDelete(editorState, backspace)) {
			if (currentField.getParentIndex() == IntegralHelper.VARIABLE) {
				integral.setIntegralAutoDefaultVariable(false);
			}
			return false;
		}
		if (backspace) { // whether "backspace" or "delete" was used
			moveToPreviousIntegralZone(editorState, integral, currentField.getParentIndex());
		} else {
			moveToNextIntegralZone(editorState, integral, currentField.getParentIndex());
		}
		return true;
	}

	private static boolean hasCharacterToDelete(EditorState editorState, boolean backspace) {
		return backspace
				? editorState.getCurrentOffsetOrSelection() > 0
				: editorState.getCurrentOffset() < editorState.getCurrentNode().size();
	}

	private boolean deleteIfAllFieldsEmpty(EditorState editorState, FunctionNode function) {
		for (int i = 0; i < function.size(); i++) {
			if (function.getChild(i).size() != 0) {
				return false;
			}
		}
		if (!(function.getParent() instanceof SequenceNode parent)) {
			return false;
		}
		int offset = function.getParentIndex();
		parent.deleteChild(offset);
		editorState.setCurrentNode(parent);
		editorState.setCurrentOffset(offset);
		return true;
	}

	private void moveToPreviousIntegralZone(
			EditorState editorState, FunctionNode integral, int currentFieldIndex) {
		if (currentFieldIndex == IntegralHelper.VARIABLE) {
			moveToIntegralZone(editorState, integral, IntegralHelper.INTEGRAND, true);
		} else if (currentFieldIndex == IntegralHelper.INTEGRAND
				&& IntegralHelper.hasLimits(integral.getName())) {
			moveToIntegralZone(editorState, integral, IntegralHelper.UPPER_LIMIT, true);
		} else {
			moveOutside(editorState, integral, false);
		}
	}

	private void moveToNextIntegralZone(
			EditorState editorState, FunctionNode integral, int currentFieldIndex) {
		if (IntegralHelper.hasLimits(integral.getName())
				&& currentFieldIndex < IntegralHelper.INTEGRAND) {
			moveToIntegralZone(editorState, integral, IntegralHelper.INTEGRAND, false);
		} else if (currentFieldIndex == IntegralHelper.INTEGRAND) {
			moveToIntegralZone(editorState, integral, IntegralHelper.VARIABLE, false);
		} else {
			moveOutside(editorState, integral, true);
		}
	}

	private void moveToIntegralZone(
			EditorState editorState, FunctionNode integral, int fieldIndex, boolean placeAtFieldEnd) {
		if (IntegralHelper.shouldRevealLimits(integral, fieldIndex)) {
			IntegralHelper.revealLimits(integral);
		}
		CursorController.moveToField(editorState, integral, fieldIndex, placeAtFieldEnd);
	}

	private boolean handleSumOrProductRemove(EditorState editorState, boolean backspace) {
		SequenceNode currentField = editorState.getCurrentNode();
		if (!(currentField.getParent() instanceof FunctionNode function)
				|| !SumProductHelper.isSumOrProduct(function)) {
			return false;
		}
		if (deleteIfAllFieldsEmpty(editorState, function)) {
			return true;
		}
		if (hasCharacterToDelete(editorState, backspace)) {
			return false;
		}
		boolean inExpression = currentField.getParentIndex() == SumProductHelper.EXPRESSION;
		if (backspace && inExpression) {
			CursorController.moveToField(editorState, function, SumProductHelper.END_VALUE, true);
		} else if (!backspace && !inExpression) {
			CursorController.moveToField(editorState, function, SumProductHelper.EXPRESSION, false);
		} else {
			moveOutside(editorState, function, !backspace);
		}
		return true;
	}

	private void moveOutside(EditorState editorState, FunctionNode function, boolean after) {
		if (function.getParent() instanceof SequenceNode parent) {
			editorState.setCurrentNode(parent);
			editorState.setCurrentOffset(function.getParentIndex() + (after ? 1 : 0));
		}
	}

	/**
	 * Deletion keys inside of a piecewise function: characters are deleted as usual. Where
	 * a zone has nothing left to delete in the direction of the key, the key only moves the
	 * cursor like the matching arrow key, so that no case is ever removed by accident. Once
	 * all zones are empty, the whole structure is removed instead.
	 * @param editorState current state
	 * @param backspace whether "backspace" or "delete" was used
	 * @return whether the key was handled
	 */
	private boolean handlePiecewiseRemove(EditorState editorState, boolean backspace) {
		SequenceNode zone = editorState.getCurrentNode();
		FunctionNode piecewise = PiecewiseHelper.getPiecewise(zone);
		if (piecewise == null) {
			return false;
		}
		if (deletePiecewiseIfEmpty(editorState, piecewise)) {
			return true;
		}
		boolean hasCharacterToDelete = backspace
				? editorState.getCurrentOffsetOrSelection() > 0
				: editorState.getCurrentOffset() < zone.size();
		if (hasCharacterToDelete) {
			return false;
		}
		moveLikeArrowKey(editorState, backspace);
		return true;
	}

	/**
	 * Deletion keys next to a piecewise function: only an unused structure is removed;
	 * otherwise the key steps into it like the matching arrow key and keeps all cases.
	 * @param editorState current state, with the cursor right before or after the structure
	 * @param piecewise piecewise function
	 * @param backspace whether "backspace" or "delete" was used
	 */
	private void removeOrEnterPiecewise(
			EditorState editorState, FunctionNode piecewise, boolean backspace) {
		if (!deletePiecewiseIfEmpty(editorState, piecewise)) {
			moveLikeArrowKey(editorState, backspace);
		}
	}

	private void moveLikeArrowKey(EditorState editorState, boolean left) {
		if (left) {
			CursorController.prevCharacter(editorState);
		} else {
			CursorController.nextCharacter(editorState);
		}
	}

	/**
	 * Remove a piecewise function without any content, leaving the cursor in its place.
	 * @param editorState current state
	 * @param piecewise piecewise function
	 * @return whether the structure was removed
	 */
	private boolean deletePiecewiseIfEmpty(EditorState editorState, FunctionNode piecewise) {
		if (!PiecewiseHelper.isEmpty(piecewise)
				|| !(piecewise.getParent() instanceof SequenceNode parent)) {
			return false;
		}
		int offset = piecewise.getParentIndex();
		parent.deleteChild(offset);
		editorState.setCurrentNode(parent);
		editorState.setCurrentOffset(offset);
		return true;
	}

	private static void delCharacters(EditorState editorState, int length0) {
		int currentOffset = editorState.getCurrentOffsetOrSelection();
		SequenceNode currentField = editorState.getCurrentNode();
		int length = length0;
		while (length > 0
				&& currentOffset > 0
				&& currentField.getChild(currentOffset - 1) instanceof CharacterNode character) {

			if (character.isOperator() || (character.isSymbol() && !character.isLetter())) {
				break;
			}
			currentField.deleteChild(currentOffset - 1);
			currentOffset--;
			length--;
		}
		editorState.setCurrentOffset(currentOffset);
	}

	/**
	 * remove characters before and after cursor
	 * @param editorState editor state
	 * @param lengthBeforeCursor number of characters before cursor to delete
	 * @param lengthAfterCursor number of characters after cursor to delete
	 */
	public void removeCharacters(
			EditorState editorState, int lengthBeforeCursor, int lengthAfterCursor) {
		if (lengthBeforeCursor == 0 && lengthAfterCursor == 0) {
			return; // nothing to delete
		}
		SequenceNode seq = editorState.getCurrentNode();
		for (int i = 0; i < lengthBeforeCursor; i++) {
			editorState.decCurrentOffset();
			if (editorState.getCurrentOffset() < 0 || editorState.getCurrentOffset() >= seq.size()) {
				RemoveContainer.withBackspace(editorState);
				return;
			}
			seq.deleteChild(editorState.getCurrentOffset());
		}
		for (int i = 0; i < lengthAfterCursor; i++) {
			seq.deleteChild(editorState.getCurrentOffset());
		}
	}

	/**
	 * set ret to characters (no digit) around cursor
	 * @param editorState current state
	 * @param ret builder for the word
	 * @return word length before cursor
	 */
	public static int getWordAroundCursor(EditorState editorState, StringBuilder ret) {
		int pos = editorState.getCurrentOffset();
		SequenceNode seq = editorState.getCurrentNode();

		StringBuilder before = new StringBuilder();
		int i;
		for (i = pos - 1; i >= 0; i--) {
			try {
				before.append(getLetter(seq.getChild(i)));
			} catch (Exception e) {
				break;
			}
		}
		int lengthBefore = pos - i - 1;

		StringBuilder after = new StringBuilder();
		for (i = pos; i < seq.size(); i++) {
			try {
				after.append(getLetter(seq.getChild(i)));
			} catch (Exception e) {
				break;
			}
		}
		before.reverse();
		ret.append(before);
		ret.append(after);

		return lengthBefore;
	}

	/**
	 * Delete selection.
	 * @param editorState current state
	 * @return success
	 */
	public static boolean deleteSelection(EditorState editorState) {
		boolean nonempty = false;
		if (editorState.getSelectionStart() != null) {
			InternalNode parent = editorState.getSelectionStart().getParent();
			if (parent instanceof SequenceNode sequence
					&& sequence.getParent() instanceof FunctionNode integral
					&& IntegralHelper.isIntegral(integral)
					&& sequence.getParentIndex() == IntegralHelper.VARIABLE) {
				integral.setIntegralAutoDefaultVariable(false);
			}

			if (isProtected(editorState.getSelectionStart())) {
				return true;
			}

			if (ArrayNode.isLocked(parent)) {
				deleteMatrixElementValue(editorState);
				return true;
			}

			int end, start;
			if (parent == null) {
				// all the formula is selected
				parent = editorState.getRootNode();
				start = 0;
				end = parent.size() - 1;
			} else {
				start = parent.indexOf(editorState.getSelectionStart());
				end = parent.indexOf(editorState.getSelectionEnd());
			}

			if (end >= 0 && start >= 0) {
				for (int i = end; i >= start; i--) {
					parent.deleteChild(i);
					nonempty = true;
				}

				editorState.setCurrentOffset(start);
				// in most cases no impact; goes to parent node when whole
				// formula selected
				if (parent instanceof SequenceNode node) {
					editorState.setCurrentNode(node);
				}
			}
		}
		editorState.resetSelection();
		return nonempty;
	}

	private static void deleteMatrixElementValue(EditorState editorState) {
		Node selectionStart = editorState.getSelectionStart();
		SequenceNode matrixElement = selectionStart instanceof SequenceNode
				? (SequenceNode) selectionStart
				: (SequenceNode) selectionStart.getParent();
		matrixElement.clearChildren();
		editorState.setCurrentOffset(0);
		editorState.setCurrentNode(matrixElement);
		editorState.resetSelection();
	}

	/**
	 * @param node to check.
	 * @return if it is protected.
	 */
	public static boolean isProtected(Node node) {
		if (!(node instanceof InternalNode)) {
			return false;
		}
		return ((InternalNode) node).isProtected();
	}

	/**
	 * @param editorState current state
	 * @param ch single char
	 * @return whether it was handled
	 */
	public boolean handleChar(EditorState editorState, char ch) {
		// backspace, delete and escape are handled for key down
		if (ch == JavaKeyCodes.VK_BACK_SPACE
				|| ch == JavaKeyCodes.VK_DELETE
				|| ch == JavaKeyCodes.VK_ESCAPE) {
			return true;
		}

		if (shouldCharBeIgnored(editorState, ch)) {
			return true;
		}

		if (plainTextMode || editorState.isInsideQuotes()) {
			handleTextModeInsert(editorState, ch);
			return true;
		}

		// Move cursor out of a recurring decimal if the typed character is not a digit
		if (editorState.isInRecurringDecimal() && !Character.isDigit(ch)) {
			CursorController.nextField(
					editorState, editorState.getCurrentNode(), CursorController.Traversal.NAVIGABLE_FIELDS);
		}

		TemplateCatalog catalog = editorState.getCatalog();

		if (!catalog.isFunctionOpenKey(ch) && ch != ',') {
			removeSyntaxPlaceholderAtCursor(editorState);
		}

		if (ch != '('
				&& ch != '{'
				&& ch != '['
				&& ch != '/'
				&& ch != '|'
				&& ch != Unicode.LFLOOR
				&& ch != Unicode.LCEIL
				&& ch != '"') {
			deleteSelection(editorState);
		}
		if (useSimpleScripts) {
			checkScriptExit(ch, editorState);
		}

		boolean handled = handleEndBlocks(editorState, ch);
		if (!handled) {
			if (catalog.isArrayCloseKey(ch)) {
				endField(editorState, ch);
				handled = true;
			} else if (catalog.isFunctionOpenKey(ch)) {
				newBraces(editorState, ch);
				handled = true;
			} else if (ch == '^') {
				newScript(editorState, Tag.SUPERSCRIPT);
				handled = true;
			} else if (Unicode.isSuperscriptDigit(ch)) {
				newScript(editorState, Tag.SUPERSCRIPT);
				newCharacter(editorState, (char) (Unicode.superscriptToNumber(ch) + '0'));
				CursorController.nextCharacter(editorState);
				handled = true;
			} else if (ch == Unicode.SUPERSCRIPT_MINUS) {
				newScript(editorState, Tag.SUPERSCRIPT);
				newCharacter(editorState, '-');
				CursorController.nextCharacter(editorState);
				handled = true;
			} else if (ch == '_') {
				newScript(editorState, Tag.SUBSCRIPT);
				handled = true;
			} else if (ch == '/' || ch == '\u00f7') {
				if (!editorState.isPreventingNestedFractions()) {
					newFunction(editorState, "frac");
				}
				handled = true;
			} else if (ch == Unicode.INVISIBLE_PLUS) {
				// skip, handled as fraction
				handled = true;
			} else if (ch == Unicode.SQUARE_ROOT) {
				newFunction(editorState, "sqrt");
				handled = true;
			} else if (isAbsDelimiter(ch)) {
				newFunction(editorState, "abs");
				handled = true;
			} else if (catalog.isArrayOpenKey(ch)) {
				newArray(editorState, 1, ch, false);
				handled = true;
			} else if (ch == Unicode.MULTIPLY || ch == Unicode.CENTER_DOT || ch == Unicode.BULLET) {
				newOperator(editorState, '*');
				handled = true;
			} else if (ch == ',' || (!allowAbs && ch == '|')) {
				handleComma(editorState);
				handled = true;
			} else if (catalog.isOperator("" + ch)) {
				newOperator(editorState, ch);
				handled = true;
			} else if (ch == 3 || ch == 22) {
				// invisible characters on MacOS
				handled = true;
			} else if (catalog.isSymbol("" + ch)) {
				newSymbol(editorState, ch);
				handled = true;
			} else if (allowSpaceReplacement && ch == ' ' && needsSpaceDisambiguation(editorState)) {
				newOperator(editorState, '*');
				handled = true;
			} else {
				// Always handled as character
				newCharacter(editorState, ch);
				handled = true;
			}
		}
		return handled;
	}

	private void handleComma(EditorState editorState) {
		if (preventDimensionChange(editorState)) {
			if (shouldMoveCursor(editorState)) {
				CursorController.nextCharacter(editorState);
			}
		} else {
			comma(editorState);
		}
	}

	private String getCurrentWord(EditorState state) {
		StringBuilder sb = new StringBuilder();
		getWordAroundCursor(state, sb);
		return sb.toString();
	}

	private boolean needsSpaceDisambiguation(EditorState state) {
		return getPreviousNode(state) instanceof CharacterNode charNode
				&& !charNode.isWordBreak()
				&& syntaxAdapter != null
				&& !syntaxAdapter.isFunction(getCurrentWord(state));
	}

	private boolean shouldCharBeIgnored(EditorState editorState, char ch) {
		SequenceNode root = editorState.getRootNode();
		return (root.isProtected() || root.isKeepCommas())
				&& !plainTextMode
				&& ignoreChars.contains(ch);
	}

	private void handleTextModeInsert(EditorState editorState, char ch) {
		removeSyntaxPlaceholderAtCursor(editorState);
		deleteSelection(editorState);

		char toInsert = ch;
		if (toInsert == '\"') {
			toInsert = getNextQuote(editorState.getCurrentNode(), editorState.getCurrentOffset());
		}

		CharacterTemplate template = catalog.getCharacter("" + toInsert);
		editorState.addArgument(template);
	}

	private char getNextQuote(SequenceNode currentField, int currentOffset) {
		for (int i = currentOffset - 1; i >= 0; i--) {
			Node argument = currentField.getChild(i);
			if (argument instanceof CharacterNode ch) {

				if (ch.isUnicode('\u201c')) {
					return '\u201d';
				} else if (ch.isUnicode('\u201d')) {
					return '\u201c';
				}
			}
		}

		return '\u201c';
	}

	private void checkScriptExit(char ch, EditorState editorState) {
		if (ch == '+' || ch == '-' || ch == '(' || ch == ')' || ch == '=' || ch == '*') {
			exitScript(Tag.SUBSCRIPT, editorState);
		}
		if (ch == '=') {
			exitScript(Tag.SUPERSCRIPT, editorState);
		}
	}

	private void exitScript(Tag subscript, EditorState state) {
		SequenceNode currentField = state.getCurrentNode();
		if (currentField.getParent() != null && currentField.getParent().hasTag(subscript)) {
			CursorController.nextCharacter(state);
		}
	}

	private boolean preventDimensionChange(EditorState editorState) {
		InternalNode parent = editorState.getCurrentNode().getParent();
		return ArrayNode.isLocked(parent)
				&& (((ArrayNode) parent).getOpenDelimiter().getCharacter() == '('
						|| ((ArrayNode) parent).getOpenDelimiter().getCharacter() == '{');
	}

	private boolean shouldMoveCursor(EditorState editorState) {
		int offset = editorState.getCurrentOffset();
		Node next = editorState.getCurrentNode().getChild(offset);
		return next != null && next.isFieldSeparator();
	}

	private boolean handleEndBlocks(EditorState editorState, char ch) {
		InternalNode parent = editorState.getCurrentNode().getParent();
		if (editorState.getSelectionStart() == null) {
			if (parent instanceof ArrayNode node) {
				return handleEndArrayNode(node, editorState, ch);
			} else if (parent instanceof FunctionNode node) {
				return handleEndFunctionNode(node, editorState, ch);
			}
		}
		return false;
	}

	private boolean handleEndArrayNode(ArrayNode arrayNode, EditorState editorState, char ch) {
		if (ch == '"' && arrayNode.getCloseDelimiter().getCharacter() == '"') {
			return handleExit(editorState, ch);
		}
		return false;
	}

	private boolean handleEndFunctionNode(
			FunctionNode functionNode, EditorState editorState, char ch) {
		if (Tag.ABS == functionNode.getName() && isAbsDelimiter(ch)) {
			Node prevArg = getPreviousNode(editorState);
			if (prevArg == null || !mathField.getCatalog().isOperator(prevArg + "")) {
				return handleExit(editorState, ch);
			}
		}
		return false;
	}

	private Node getPreviousNode(EditorState editorState) {
		SequenceNode currentField = editorState.getCurrentNode();
		int offset = editorState.getCurrentOffset();
		return currentField.getChild(offset - 1);
	}

	private boolean handleExit(EditorState editorState, char ch) {
		SequenceNode currentField = editorState.getCurrentNode();

		int offset = editorState.getCurrentOffset();

		Node nextArg = currentField.getChild(offset);

		if (nextArg == null) {
			endField(editorState, ch);
		}
		return nextArg == null;
	}

	private void comma(EditorState editorState) {
		int offset = editorState.getCurrentOffset();
		SequenceNode currentField = editorState.getCurrentNode();
		if (currentField.getChild(offset) != null && currentField.getChild(offset).isFieldSeparator()) {
			CursorController.nextCharacter(editorState);
			return;
		}

		newOperator(editorState, ',');
	}

	/**
	 * Get content from clipboard and paste it to the field (desktop only).
	 */
	public void paste() {
		if (mathField != null) {
			mathField.paste();
		}
	}

	/**
	 * Copy selection from editor to clipboard.
	 * @return whether there was something to copy
	 */
	public boolean copy() {
		if (mathField != null && mathField.getInternal().getEditorState().hasSelection()) {
			mathField.copy();
			return true;
		}
		return false;
	}

	/**
	 * Handle tab key.
	 * @param shiftDown whether shift is pressed
	 * @return tab handling
	 */
	public boolean handleTab(boolean shiftDown) {
		if (mathField != null) {
			return mathField.getInternal().onTab(shiftDown);
		}
		return true;
	}

	/**
	 * Add mixed number, move to numerator if integer part present
	 * @param state current state
	 */
	public void addMixedNumber(EditorState state) {
		FunctionTemplate template = catalog.getGeneral(Tag.FRAC);
		FunctionNode function = new FunctionNode(template);
		function.setPreventingNestedFractions(true);
		initArguments(function, 0);
		Node prev = state.getCurrentNode().getChild(state.getCurrentOffset() - 1);
		state.getCurrentNode().addChild(state.getCurrentOffset(), function);
		if (prev instanceof CharacterNode node && node.isDigit()) {
			state.setCurrentNode(function.getChild(0));
			state.setCurrentOffset(0);
		}
	}

	/**
	 * @param editorFeatures set of available editor features
	 */
	public void setEditorFeatures(@Nullable EditorFeatures editorFeatures) {
		this.editorFeatures = editorFeatures;
	}

	/**
	 * @return Set of available editor features
	 */
	public @Nullable EditorFeatures getEditorFeatures() {
		return editorFeatures;
	}

	/**
	 * @param exp string in any convertible syntax (LaTeX, MathML, ...)
	 * @return string in editor syntax
	 */
	public String convert(String exp) {
		return syntaxAdapter == null ? exp : syntaxAdapter.convert(exp);
	}

	private @Nullable String getTemplateCommand(String commandName) {
		String internalName =
				TemplateCommands.isTemplateCommand(commandName) || commandSyntaxLookup == null
						? commandName
						: commandSyntaxLookup.getInternalCommand(commandName);
		return TemplateCommands.isTemplateCommand(internalName) ? internalName : null;
	}

	/**
	 * @param text input text
	 * @return input text with the internal integral, sum or product command name
	 */
	public String normalizeTemplateCommand(String text) {
		int commandEnd = text.indexOf(FUNCTION_OPEN_KEY);
		if (commandEnd < 1) {
			return text;
		}
		String internalName = getTemplateCommand(text.substring(0, commandEnd));
		return internalName == null ? text : internalName + text.substring(commandEnd);
	}

	/**
	 * @return whether mixed numbers are supported
	 */
	public boolean supportsMixedNumbers() {
		return editorFeatures == null || editorFeatures.areMixedNumbersEnabled();
	}

	public static class FunctionPower {
		/** subscript or superscript */
		public FunctionNode script;

		public FunctionNode subscript;
		public String name;
	}

	private boolean isAbsDelimiter(char ch) {
		return allowAbs && ch == '|';
	}
}
