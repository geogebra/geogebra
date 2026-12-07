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

package org.geogebra.web.awt;

import org.geogebra.common.awt.AwtFactory;
import org.geogebra.common.awt.GAffineTransform;
import org.geogebra.common.awt.GBasicStroke;
import org.geogebra.common.awt.GBufferedImage;
import org.geogebra.common.awt.GColor;
import org.geogebra.common.awt.GComposite;
import org.geogebra.common.awt.GDimension;
import org.geogebra.common.awt.GFont;
import org.geogebra.common.awt.GFontRenderContext;
import org.geogebra.common.awt.GPaint;
import org.geogebra.common.awt.GPathIterator;
import org.geogebra.common.awt.GRectangle2D;
import org.geogebra.common.awt.GShape;
import org.geogebra.common.awt.MyImage;
import org.geogebra.common.awt.VectorPatternPaint;
import org.geogebra.ggbjdk.java.awt.geom.GeneralPath;
import org.geogebra.ggbjdk.java.awt.geom.Path2D;
import org.geogebra.ggbjdk.java.awt.geom.Shape;
import org.geogebra.gwtutil.JsObject;
import org.gwtproject.canvas.client.Canvas;
import org.gwtproject.dom.client.Element;

import elemental2.core.JsArray;
import elemental2.dom.BaseRenderingContext2D;
import elemental2.dom.CanvasPattern;
import elemental2.dom.CanvasRenderingContext2D;
import elemental2.dom.DOMMatrix;
import elemental2.dom.DomGlobal;
import elemental2.dom.HTMLCanvasElement;
import elemental2.dom.HTMLImageElement;
import jsinterop.base.Js;

public class GGraphics2DW implements GGraphics2DWI {

	protected final Canvas canvas;
	private JLMContext2D context;

	private GFontW currentFont = new GFontW("normal");
	protected GColor color = GColor.newColor(255, 255, 255, 255);

	private int canvasWidth;
	private int canvasHeight;

	/**
	 * the pixel ratio of the canvas.
	 */
	private double devicePixelRatio = 1;

	private final double[] coords = new double[6];
	private boolean debug = DomGlobal.location.search.contains("GeoGebraDebug=graphics");
	private boolean setFontFailed = false;

	/**
	 * @param canvas
	 *            canvas widget
	 */
	public GGraphics2DW(Canvas canvas) {
		this.canvas = canvas;
		setDirection();
		this.context = JLMContextHelper.as(canvas.getContext2d());
		if (context != null) { // check for 3D view
			this.context.initTransform();
		}
		updateCanvasColor();
		preventContextMenu(canvas.getElement());
	}

	/**
	 * GGB-1780 special method for SVG export this.canvas not set
	 *
	 * @param ctx
	 *            context; doesn't belong to canvas
	 */
	public GGraphics2DW(CanvasRenderingContext2D ctx) {
		// HACK
		this.canvas = null;
		// could also try this if necessary
		// this.canvas = Canvas.createIfSupported();

		this.context = JLMContextHelper.as(ctx);
		this.context.initTransform();
		updateCanvasColor();
	}

	protected void setContext(JLMContext2D context) {
		this.context = context;
	}

	/**
	 * Change how images are drawn on canvas.
	 *
	 * @param interpolate
	 *            whether to use interpolation
	 */
	public void setImageInterpolation(boolean interpolate) {
		// canvas.getContext2d() doesn't work with canvas2svg.js
		try {
			context.imageSmoothingEnabled = interpolate;
		} catch (Exception expected) {
			// do nothing
		}
	}

	/**
	 * If we allow right-to left direction * checkboxes have their labels to the
	 * right * labels are drawn to the right, hence the check to fit in screen
	 * will probably fail * labels are malformed, eg )A=(1,2
	 */
	private void setDirection() {
		getElement().setDir("ltr");
	}

	/**
	 * @param canvas
	 *            canvas
	 * @param resetColor
	 *            whether to reset the colors
	 */
	public GGraphics2DW(Canvas canvas, boolean resetColor) {
		this(canvas);
		if (resetColor) {
			updateCanvasColor();
		}
	}

	/**
	 * @param element element to disable
	 */
	public static void preventContextMenu(Element element) {
		Js.<elemental2.dom.HTMLElement>uncheckedCast(element).addEventListener("contextmenu", (e) -> {
			e.preventDefault();
			e.stopPropagation();
		});
	}

	@Override
	public void drawStraightLine(double x1, double y1, double x2, double y2) {
		int width = (int) context.getLineWidth();
		context.beginPath();

		if (isOdd(width)) {
			context.moveTo(Math.floor(x1) + 0.5, Math.floor(y1) + 0.5);
			context.lineTo(Math.floor(x2) + 0.5, Math.floor(y2) + 0.5);
		} else {
			context.moveTo(Math.round(x1), Math.round(y1));
			context.lineTo(Math.round(x2), Math.round(y2));
		}

		context.stroke();
	}

	@Override
	public void startGeneralPath() {
		context.beginPath();
	}

	@Override
	public void addStraightLineToGeneralPath(double x1, double y1, double x2, double y2) {
		int width = (int) context.getLineWidth();
		if (isOdd(width)) {
			context.moveTo(Math.floor(x1) + 0.5, Math.floor(y1) + 0.5);
			context.lineTo(Math.floor(x2) + 0.5, Math.floor(y2) + 0.5);
		} else {
			context.moveTo(Math.round(x1), Math.round(y1));
			context.lineTo(Math.round(x2), Math.round(y2));
		}
	}

	@Override
	public void endAndDrawGeneralPath() {
		context.stroke();
	}

	/**
	 * Create a path in the context (without drawing it).
	 * @param shape shape to draw
	 * @param context context
	 * @param coords segment coordinates (for caching)
	 */
	public static void doDrawShape(Shape shape, JLMContext2D context, double[] coords) {
		context.beginPath();
		GPathIterator it = shape.getPathIterator(null);

		while (!it.isDone()) {
			int cu = it.currentSegment(coords);
			switch (cu) {
				default:
					// do nothing
					break;
				case GPathIterator.SEG_MOVETO:
					context.moveTo(coords[0], coords[1]);
					break;
				case GPathIterator.SEG_LINETO:
					context.lineTo(coords[0], coords[1]);
					break;
				case GPathIterator.SEG_CUBICTO:
					context.bezierCurveTo(coords[0], coords[1], coords[2], coords[3], coords[4], coords[5]);
					break;
				case GPathIterator.SEG_QUADTO:
					context.quadraticCurveTo(coords[0], coords[1], coords[2], coords[3]);
					break;
				case GPathIterator.SEG_CLOSE:
					context.closePath();
			}
			it.next();
		}
		// this.closePath();
	}

	/**
	 * Draw shape with extra debugging dots.
	 *
	 * @param shape
	 *            shape
	 */
	public void debug(GShape shape) {

		GPathIterator it = shape.getPathIterator(null);

		while (!it.isDone()) {
			int cu = it.currentSegment(coords);
			switch (cu) {
				default:
					// do nothing
					break;
				case GPathIterator.SEG_MOVETO:
					ellipse(coords[0], coords[1], GColor.GREEN);
					break;
				case GPathIterator.SEG_LINETO:
					ellipse(coords[0], coords[1], GColor.BLUE);
					break;
				case GPathIterator.SEG_CUBICTO:
					ellipse(coords[0], coords[1], GColor.YELLOW);
					ellipse(coords[2], coords[3], GColor.YELLOW);
					ellipse(coords[4], coords[5], GColor.RED);
					break;
				case GPathIterator.SEG_QUADTO:
					context.quadraticCurveTo(coords[0], coords[1], coords[2], coords[3]);
					break;
				case GPathIterator.SEG_CLOSE:
					context.closePath();
			}
			it.next();
		}

		// this.closePath();
	}

	private void ellipse(double d, double e, GColor color) {
		setColor(color);
		context.beginPath();
		context.arc(d, e, 1, 0, 6.28);
		context.closePath();
		context.stroke();
	}

	@Override
	public void drawString(String str, int x, int y) {
		if (!setFontFailed) {
			context.fillText(str, x, y);
		}
	}

	@Override
	public void drawString(String str, double x, double y) {
		if (!setFontFailed) {
			context.fillText(str, x, y);
		}
	}

	/**
	 * Draws a stroke for a string.
	 *
	 * @param str
	 *            the <code>String</code> to be rendered
	 * @param x
	 *            the x coordinate of the location where the <code>String</code>
	 *            should be rendered
	 * @param y
	 *            the y coordinate of the location where the <code>String</code>
	 *            should be rendered
	 */
	public void drawStringStroke(String str, double x, double y) {
		if (!setFontFailed) {
			context.strokeText(str, x, y);
		}
	}

	/**
	 * Sets stroke width
	 *
	 * @param w
	 *            stroke width
	 */
	public void setStrokeLineWidth(double w) {
		context.setLineWidth(w);
	}

	@Override
	public void setComposite(GComposite comp) {
		context.globalAlpha = ((GAlphaCompositeW) comp).getAlpha();
	}

	/**
	 * Set a SVG pattern.
	 *
	 * @param svgPaint
	 *            SVG pattern
	 */
	public void setPaintSVG(final VectorPatternPaint svgPaint) {
		GGraphics2DW content = (GGraphics2DW) svgPaint.getPatternGraphics();
		int width = svgPaint.getWidth();
		int height = svgPaint.getHeight();
		Canvas2Svg canvas2Svg = Js.uncheckedCast(context);
		try {
			Canvas2Svg.SVGPattern pattern = canvas2Svg.createPattern(content.getContext(), "repeat");
			elemental2.dom.Element root = pattern.getRoot();
			if (root != null) {
				root.setAttribute(
						"viewBox",
						+svgPaint.getStartX() + " " + svgPaint.getStartY() + " " + width + " " + height);
				root.setAttribute("width", width);
				root.setAttribute("height", height);
			}
			canvas2Svg.setFillStyle(pattern);
		} catch (Exception ex) {
			Log.debug(ex.getMessage());
		}
	}

	/**
	 * Set a PDF pattern.
	 *
	 * @param pdfPaint
	 *            SVG pattern
	 */
	public void setPaintPDF(final VectorPatternPaint pdfPaint) {
		GGraphics2DW content = (GGraphics2DW) pdfPaint.getPatternGraphics();
		double width = pdfPaint.getWidth();
		double height = pdfPaint.getHeight();
		double startX = pdfPaint.getStartX();
		double startY = pdfPaint.getStartY();
		Canvas2Pdf.PdfContext canvas2Pdf = Js.uncheckedCast(context);
		try {
			JsObject.of(content.getContext())
					.set("boundingBox", JsArray.of(startX, startY, startX + width, startY + height));
			CanvasPattern pattern = canvas2Pdf.createPattern(content.getContext(), "repeat");
			canvas2Pdf.fillStyle = BaseRenderingContext2D.FillStyleUnionType.of(pattern);
		} catch (Exception ex) {
			Log.debug(ex.getMessage());
		}
	}

	@Override
	public void setPaint(final GPaint paint) {
		if (paint instanceof VectorPatternPaint) {
			if (((VectorPatternPaint) paint).type == VectorPatternPaint.VectorType.SVG) {
				setPaintSVG((VectorPatternPaint) paint);
			}
			if (((VectorPatternPaint) paint).type == VectorPatternPaint.VectorType.PDF) {
				setPaintPDF((VectorPatternPaint) paint);
			}
			return;
		}

		if (paint instanceof GColor) {
			setColor((GColor) paint);
		} else if (paint instanceof GGradientPaintW) {
			((GGradientPaintW) paint).apply(context);
			color = null;
		} else if (paint instanceof GTexturePaintW) {
			try { // bug in Firefox
				// https://groups.google.com/forum/#!msg/craftyjs/3qRwn_cW1gs/DdPTaCD81ikJ
				// NS_ERROR_NOT_AVAILABLE: Component is not available
				// https://bugzilla.mozilla.org/show_bug.cgi?id=574330
				final GBufferedImageW bi = ((GTexturePaintW) paint).getImg();
				CanvasPattern ptr;
				if (bi.hasCanvas()) {
					ptr = context.createPattern(bi.getCanvasElement(), "repeat");
					double scale =
							((GTexturePaintW) paint).getAnchor().getWidth() / bi.getCanvasElement().width;

					scalePattern(ptr, scale);

					context.setFillStyle(ptr);
					color = null;
				} else if (bi.isLoaded()) {
					ptr = context.createPattern(bi.getImageElement(), "repeat");
					context.setFillStyle(ptr);
					color = null;
				} else {
					bi.getImageElement().addEventListener("load", (event) -> {
						CanvasPattern ptr1 = context.createPattern(bi.getImageElement(), "repeat");
						context.setFillStyle(ptr1);
						color = null;
					});
				}
			} catch (Throwable e) {
				Log.debug(e.getMessage());
			}
		} else {
			Log.debug("unknown paint type");
		}
	}

	private void scalePattern(CanvasPattern ptr, double scale) {
		if (scale != 1) {
			ptr.setTransform(new DOMMatrix(new double[] {scale, 0, 0, scale, 0, 0}));
		}
	}

	@Override
	public void setStroke(GBasicStroke stroke) {
		if (stroke != null) {
			context.setLineWidth(stroke.getLineWidth());
			context.setLineCap(GBasicStrokeW.getEndCapString(stroke));
			context.setLineJoin(GBasicStrokeW.getLineJoinString(stroke));

			double[] dasharr = stroke.getDashArray();
			if (dasharr != null) {
				context.setLineDash(dasharr);
			} else {
				context.setLineDash(JsArray.of());
			}
		}
	}

	@Override
	public void setRenderingHint(int hintKey, int hintValue) {
		// nothing to do
	}

	@Override
	public void translate(double tx, double ty) {
		context.translate2(tx, ty);
	}

	@Override
	public void scale(double sx, double sy) {
		context.scale2(sx, sy);
	}

	@Override
	public void transform(GAffineTransform tx) {
		context.transform2(
				tx.getScaleX(),
				tx.getShearY(),
				tx.getShearX(),
				tx.getScaleY(),
				tx.getTranslateX(),
				tx.getTranslateY());
	}

	@Override
	public GComposite getComposite() {
		return new GAlphaCompositeW(context.globalAlpha);
	}

	@Override
	public GColor getBackground() {
		return GColor.WHITE;
	}

	@Override
	public GFontRenderContext getFontRenderContext() {
		return new GFontRenderContextW(context);
	}

	@Override
	public GColor getColor() {
		return color;
	}

	@Override
	public GFontW getFont() {
		return currentFont;
	}

	int physicalPX(int logicalPX) {
		return (int) (logicalPX * getDevicePixelRatio());
	}

	@Override
	public void setCoordinateSpaceSize(int width, int height) {
		setCanvasSize(width, height);
		if (context != null) { // check for 3D view
			context.resetTransform(getDevicePixelRatio());
		}
		setPixelSize(width, height);
		this.updateCanvasColor();
	}

	protected void setCanvasSize(int width, int height) {
		canvas.setCoordinateSpaceWidth(physicalPX(width));
		canvas.setCoordinateSpaceHeight(physicalPX(height));
	}

	@Override
	public void setCoordinateSpaceSizeNoTransformNoColor(int width, int height) {
		setCanvasSize(width, height);
		setPixelSize(width, height);
	}

	@Override
	public int getOffsetWidth() {
		if (canvas == null) {
			return canvasWidth;
		}
		int width = canvas.getOffsetWidth();
		return width == 0 ? canvasWidth : width;
	}

	@Override
	public int getOffsetHeight() {
		if (canvas == null) {
			return canvasHeight;
		}
		int height = canvas.getOffsetHeight();
		return height == 0 ? canvasHeight : height;
	}

	@Override
	public int getCoordinateSpaceWidth() {
		return canvas.getCoordinateSpaceWidth();
	}

	@Override
	public int getCoordinateSpaceHeight() {
		return canvas.getCoordinateSpaceHeight();
	}

	@Override
	public int getAbsoluteTop() {
		return canvas.getAbsoluteTop();
	}

	@Override
	public int getAbsoluteLeft() {
		return canvas.getAbsoluteLeft();
	}

	@Override
	public void setFont(GFont font) {
		setFontFailed = false;
		if (font instanceof GFontW) {
			currentFont = (GFontW) font;
			try {
				context.setFont(currentFont.getFullFontString());
			} catch (Throwable t) {
				setFontFailed = true;
				Log.debug("problem setting font: " + currentFont.getFullFontString());
			}
		}
	}

	@Override
	public void setColor(GColor fillColor) {
		// checking for the same color here speeds up axis drawing by 25%
		if (fillColor.equals(color)) {
			return;
		}
		// but it seems that setColor is not only for setting "color",
		// but also for setFillStyle and setStrokeStyle,
		// and it seems that this is necessary to run,
		// until a better solution is found - see ticket #4291

		this.color = fillColor;
		updateCanvasColor();
	}

	@Override
	public void updateCanvasColor() {
		if (color == null || context == null) {
			return;
		}
		String colorStr = "rgba(" + color.getRed() + "," + color.getGreen() + "," + color.getBlue()
				+ "," + (color.getAlpha() / 255d) + ")";
		context.setStrokeStyle(colorStr);
		context.setFillStyle(colorStr);
	}

	@Override
	public void fillRect(int x, int y, int w, int h) {
		context.fillRect(x, y, w, h);
	}

	@Override
	public void clearRect(int x, int y, int w, int h) {
		context.clearRect(x, y, w, h);
	}

	@Override
	public void drawLine(int x1, int y1, int x2, int y2) {

		/*
		 * TODO: there is some differences between the result of
		 * geogebra.awt.Graphics.drawLine(...) function. Here is an attempt to
		 * make longer the vertical and horizontal lines:
		 *
		 * int x_1 = Math.min(x1,x2); int y_1 = Math.min(y1,y2); int x_2 =
		 * Math.max(x1,x2); int y_2 = Math.max(y1,y2);
		 *
		 * if(x1==x2){ y_1--; y_2++; } else if(y1==y2){ x_1--; x_2++; }
		 *
		 * context.beginPath(); context.moveTo(x_1, y_1); context.lineTo(x_2,
		 * y_2); context.closePath(); context.stroke();
		 */
		context.beginPath();
		context.moveTo(x1, y1);
		context.lineTo(x2, y2);
		context.closePath();
		context.stroke();
	}

	@Override
	public void setClip(GShape shape) {
		doSetClip(shape, true);
	}

	private void doSetClip(GShape shape, boolean saveContext) {
		if (shape == null) {
			resetClip();
			return;
		}

		if (saveContext) {
			context.saveTransform();
		}

		doDrawShape((Shape) shape, context, coords);

		context.clip();
	}

	@Override
	public void draw(GShape shape) {
		if (shape == null) {
			Log.debug("Error in draw");
			return;
		}
		doDrawShape((Shape) shape, context, coords);
		context.stroke();
		if (debug) {
			debug(shape);
		}
	}

	@Override
	public void fill(GShape shape) {
		if (shape == null) {
			Log.debug("Error in EuclidianView.draw");
			return;
		}

		doDrawShape((Shape) shape, context, coords);

		/*
		 * App.debug((shape instanceof GeneralPath)+""); App.debug((shape
		 * instanceof GeneralPathClipped)+"");
		 * App.debug((shape.getClass().toString())+"");
		 */

		// default winding rule changed for ggb50 (for Polygons) #3983
		if (shape instanceof GeneralPath) {
			GeneralPath gp = (GeneralPath) shape;
			int rule = gp.getWindingRule();
			if (rule == Path2D.WIND_EVEN_ODD) {
				context.fill("evenodd");
			} else {
				// context.fill("") differs between browsers
				context.fill();
			}
		} else {
			context.fill();
		}
		if (debug) {
			debug(shape);
		}
	}

	@Override
	public void drawRect(int x, int y, int width, int height) {
		context.beginPath();
		context.rect(x, y, width, height);
		context.stroke();
	}

	@Override
	public void setClip(double x, double y, double width, double height) {
		setClip(x, y, width, height, true);
	}

	@Override
	public void setClip(double x, double y, double width, double height, boolean saveContext) {
		GRectangle2D sh = AwtFactory.getPrototype().newRectangle2D();
		sh.setRect(x, y, width, height);
		doSetClip(sh, saveContext);

		/*
		 * alternative: makes clipping bad, see #3212
		 *
		 * //context.save(); context.beginPath(); context.moveTo(x, y);
		 * context.lineTo(x + width, y); context.lineTo(x + width, y + height);
		 * context.lineTo(x , y + height); context.lineTo(x , y);
		 * //context.closePath(); context.clip();
		 */
	}

	/**
	 * @param width
	 *            CSS width in pixels
	 * @param height
	 *            CSS height in pixels
	 */
	public void setPixelSize(int width, int height) {
		this.canvasWidth = width;
		this.canvasHeight = height;
		if (canvas != null) {
			canvas.setPixelSize(width, height);
		}
	}

	@Override
	public void setPreferredSize(GDimension preferredSize) {
		int width = Math.max(0, preferredSize.getWidth());
		int height = Math.max(0, preferredSize.getHeight());
		setPixelSize(width, height);

		// do not use getOffsetWidth here,
		// as it is prepared by the browser and not yet ready...
		// if preferredSize can be negative, have a check for it instead
		setCoordinateSpaceSize(width, height);
	}

	@Override
	public Canvas getCanvas() {
		return this.canvas;
	}

	@Override
	public Element getElement() {
		return this.canvas.getElement();
	}

	@Override
	public void drawRoundRect(int x, int y, int width, int height, int arcWidth, int arcHeight) {
		// arcHeight ignored
		roundRect(x, y, width, height, arcWidth / 2.0);
		context.stroke();
	}

	@Override
	public void drawRoundRect(
			double x, double y, double width, double height, double arcWidth, double arcHeight) {
		// arcHeight ignored
		roundRect(x, y, width, height, arcWidth / 2.0);
		context.stroke();
	}

	@Override
	public void fillRoundRect(
			double x, double y, double width, double height, double arcWidth, double arcHeight) {
		// arcHeight ignored
		roundRect(x, y, width, height, arcWidth / 2.0);
		context.fill();
	}

	/**
	 * Using bezier curves rather than arcs so that PDF export works
	 *
	 * @param x
	 *            left
	 * @param y
	 *            top
	 * @param w
	 *            width
	 * @param h
	 *            height
	 * @param r
	 *            radius
	 */
	private void roundRect(double x, double y, double w, double h, double r) {

		// gives good approximation to circular arc
		double K = 4.0 / 3 * (Math.sqrt(2) - 1);

		double right = x + w;
		double bottom = y + h;
		context.beginPath();

		context.moveTo(x + r, y);
		context.lineTo(right - r, y);
		context.bezierCurveTo(right + r * (K - 1), y, right, y + r * (1 - K), right, y + r);
		context.lineTo(right, bottom - r);
		context.bezierCurveTo(
				right, bottom + r * (K - 1), right + r * (K - 1), bottom, right - r, bottom);
		context.lineTo(x + r, bottom);
		context.bezierCurveTo(x + r * (1 - K), bottom, x, bottom + r * (K - 1), x, bottom - r);
		context.lineTo(x, y + r);
		context.bezierCurveTo(x, y + r * (1 - K), x + r * (1 - K), y, x + r, y);

		context.closePath();
	}

	@Override
	public void fillRoundRect(int x, int y, int width, int height, int arcWidth, int arcHeight) {
		roundRect(x, y, width, height, arcHeight / 2d);
		context.fill("evenodd");
	}

	@Override
	public void setAntialiasing() {
		// not needed
	}

	@Override
	public void setTransparent() {
		setComposite(GAlphaCompositeW.SRC);
	}

	/**
	 * Fill the whole rectangle with color.
	 *
	 * @param color
	 *            fill color
	 */
	@Override
	public void fillWith(GColor color) {
		this.setColor(color);
		this.fillRect(0, 0, getOffsetWidth(), getOffsetHeight());
	}

	/**
	 * Clears the whole graphics.
	 */
	@Override
	public void clearAll() {
		double scale = getScale();
		context.saveTransform();
		context.setTransform2(scale, 0, 0, scale, 0, 0);
		clearRect(0, 0, getOffsetWidth(), getOffsetHeight());
		context.restoreTransform();
	}

	/**
	 * @return device pixel ratio
	 */
	public double getScale() {
		return devicePixelRatio;
	}

	@Override
	public JLMContext2D getContext() {
		return context;
	}

	@Override
	public Object setInterpolationHint(boolean needsInterpolationRenderingHint) {
		this.setImageInterpolation(needsInterpolationRenderingHint);
		return null;
	}

	@Override
	public void resetInterpolationHint(Object oldInterpolationHint) {
		this.setImageInterpolation(true);
		this.color = null;
	}

	@Override
	public void drawImage(GBufferedImage img, int x, int y) {
		GBufferedImageW bi = (GBufferedImageW) img;
		if (bi == null) {
			return;
		}
		try {
			if (bi.hasCanvas() && canvas != null) {
				int width = bi.getCanvas().getCoordinateSpaceWidth();
				int height = bi.getCanvas().getCoordinateSpaceHeight();

				// zero width canvas throws error in FF
				if (width > 0) {
					context.drawImage(
							bi.getCanvasElement(),
							0,
							0,
							width,
							height,
							x,
							y,
							checkSize(width, bi, getCoordinateSpaceWidth()),
							checkSize(height, bi, getCoordinateSpaceHeight()));
				}
			} else {
				context.drawImage(
						bi.getImageElement(),
						0,
						0,
						bi.getWidth(),
						bi.getHeight(),
						x,
						y,
						this.getOffsetWidth(),
						this.getOffsetHeight());
			}
		} catch (Exception e) {
			Log.debug("error in drawImage(): " + e.getMessage());
		}
	}

	private static double checkSize(int imgSize, GBufferedImageW bi, int fullSize) {
		double realSize = imgSize / bi.getPixelRatio();
		if (realSize >= fullSize - 1 && realSize <= fullSize + 1) {
			return fullSize;
		}
		return realSize;
	}

	@Override
	public void drawImage(MyImage img, int x, int y) {
		MyImageW imageW = (MyImageW) img;
		imageW.render(context, x, y);
	}

	@Override
	public void drawImage(
			MyImage img, int sx, int sy, int sw, int sh, int dx, int dy, int dw, int dh) {
		context.drawImage(((MyImageW) img).getImage(), sx, sy, sw, sh, dx, dy, dw, dh);
	}

	@Override
	public void drawImage(MyImage img, int dx, int dy, int dw, int dh) {
		context.drawImage(((MyImageW) img).getImage(), dx, dy, dw, dh);
	}

	@Override
	public void setShadowProperties(
			String color, double shadowOffsetX, double shadowOffsetY, double shadowBlur) {
		context.shadowColor = color;
		context.shadowOffsetX = shadowOffsetX;
		context.shadowOffsetY = shadowOffsetY;
		context.shadowBlur = shadowBlur;
	}

	@Override
	public void clearShadow() {
		context.shadowOffsetX = 0;
		context.shadowOffsetY = 0;
		context.shadowBlur = 0;
		context.shadowColor = GColor.BLACK.toString();
	}

	/**
	 * @param img image element
	 * @param x left
	 * @param y top
	 */
	public void drawImage(HTMLImageElement img, int x, int y) {
		context.drawImage(img, x, y);
	}

	/**
	 * @param img image element
	 * @param x left
	 * @param y top
	 * @param width width
	 * @param height height
	 */
	public void drawImage(HTMLCanvasElement img, int x, int y, int width, int height) {
		context.drawImage(img, x, y, width, height);
	}

	@Override
	public void saveTransform() {
		color = null; // saveTransform changes color in context, cached color needs reset too
		context.saveTransform();
	}

	@Override
	public void restoreTransform() {
		color = null; // restoreTransform changes color in context, cached color needs reset too
		context.restoreTransform();
	}

	@Override
	public void forceResize() {
		int width = canvas.getOffsetWidth();
		int height = canvas.getOffsetHeight();
		if (width > 0) {
			setCoordinateSpaceSize(width - 1, height);
			setCoordinateSpaceSize(width, height);
		}
	}

	@Override
	public void resetClip() {
		context.restoreTransform();
	}

	/**
	 * Start debugging
	 */
	@Override
	public void startDebug() {
		debug = true;
	}

	@Override
	public double getDevicePixelRatio() {
		return devicePixelRatio;
	}

	@Override
	public void setDevicePixelRatio(double devicePixelRatio) {
		if (devicePixelRatio != 0) { // GGB-2355
			this.devicePixelRatio = devicePixelRatio;
		}
	}

	@Override
	public boolean isAttached() {
		return canvas != null && canvas.isAttached();
	}

	@Override
	public int embed() {
		return 0; // no layers
	}

	@Override
	public void resetLayer() {
		// no layers
	}

	static boolean isOdd(int i) {
		return (i % 2) != 0;
	}
}
