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

import java.util.HashMap;
import java.util.Map;

import org.geogebra.common.awt.GPoint2D;
import org.geogebra.editor.share.serializer.TeXBuilder;
import org.geogebra.editor.share.tree.Node;
import org.geogebra.editor.share.tree.SequenceNode;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.himamis.retex.renderer.share.Box;
import com.himamis.retex.renderer.share.BoxConsumer;
import com.himamis.retex.renderer.share.BoxPosition;
import com.himamis.retex.renderer.share.TeXIcon;
import com.himamis.retex.renderer.share.platform.graphics.Insets;

/**
 * Caret positions of a formula, measured in one pass over its layout. Use it to find the
 * caret position that is closest to a pointer.
 */
public final class CaretPositions {

	private final TeXBuilder texBuilder;
	private final double size;
	private final double rootHeight;
	private final Insets insets;
	private final @Nullable SequenceNode caretField;
	private final Map<Node, NodeBox> boxes = new HashMap<>();

	/**
	 * @param texBuilder builder that created the icon
	 * @param icon formula icon
	 * @param size font size of the icon
	 * @param caretField field that held the caret when the icon was built
	 */
	CaretPositions(
			@NonNull TeXBuilder texBuilder,
			@NonNull TeXIcon icon,
			double size,
			@Nullable SequenceNode caretField) {
		this.texBuilder = texBuilder;
		this.size = size;
		this.caretField = caretField;
		Box root = icon.getBox();
		rootHeight = root.getHeight();
		insets = icon.getInsets();
		root.inspect(new NodeBoxCollector(), BoxPosition.ZERO);
	}

	/**
	 * Gives the left end of the caret's baseline, in the coordinates of the drawn formula.
	 * @param field field of the caret
	 * @param offset offset of the caret in the field
	 * @return caret position, or null if the caret is not drawn at this position
	 */
	public @Nullable GPoint2D getPosition(@NonNull SequenceNode field, int offset) {
		NodeBox nodeBox = getNodeBox(field, offset);
		if (nodeBox == null) {
			return null;
		}
		double width = offset == 0 ? 0 : nodeBox.width();
		return new GPoint2D(
				insets.left + size * (nodeBox.position().x() + width),
				insets.top + size * (rootHeight + nodeBox.position().baseline()));
	}

	private @Nullable NodeBox getNodeBox(SequenceNode field, int offset) {
		if (field.size() == 0) {
			return boxes.get(field == caretField ? TeXBuilder.SELECTION : field);
		}
		return boxes.get(field.getChild(offset == 0 ? 0 : offset - 1));
	}

	private record NodeBox(BoxPosition position, double width) {}

	private final class NodeBoxCollector implements BoxConsumer {

		@Override
		public void handle(Box box, BoxPosition position) {
			Node node = texBuilder.getNode(box.getAtom());
			if (node != null) {
				// like CursorBoxConsumer, the last box of a node wins
				boxes.put(node, new NodeBox(position, box.getWidth()));
			}
		}
	}
}
