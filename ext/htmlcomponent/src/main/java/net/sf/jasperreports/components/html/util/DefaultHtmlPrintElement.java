/*
 * JasperReports - Free Java Reporting Library.
 * Copyright (C) 2001 - 2023 Cloud Software Group, Inc. All rights reserved.
 * http://www.jaspersoft.com
 *
 * Unless you have purchased a commercial license agreement from Jaspersoft,
 * the following license terms apply:
 *
 * This program is part of JasperReports.
 *
 * JasperReports is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * JasperReports is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with JasperReports. If not, see <http://www.gnu.org/licenses/>.
 */
package net.sf.jasperreports.components.html.util;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URL;

import javax.imageio.ImageIO;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import javax.swing.JEditorPane;
import javax.swing.text.Document;
import javax.swing.text.Element;
import javax.swing.text.View;
import javax.swing.text.ViewFactory;
import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.ImageView;

import net.sf.jasperreports.components.html.HtmlComponent;
import net.sf.jasperreports.components.html.HtmlComponentProperties;
import net.sf.jasperreports.engine.JRComponentElement;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRGenericPrintElement;
import net.sf.jasperreports.engine.JRPrintImage;
import net.sf.jasperreports.engine.JRRuntimeException;
import net.sf.jasperreports.engine.JasperReportsContext;
import net.sf.jasperreports.engine.base.JRBasePrintImage;
import net.sf.jasperreports.engine.type.HorizontalImageAlignEnum;
import net.sf.jasperreports.engine.type.ScaleImageEnum;
import net.sf.jasperreports.engine.type.VerticalImageAlignEnum;
import net.sf.jasperreports.engine.util.JRExpressionUtil;
import net.sf.jasperreports.renderers.AwtComponentRendererImpl;
import net.sf.jasperreports.renderers.SimpleDataRenderer;

/**
 * Renders HTML with a Swing {@link JEditorPane} (works headless, no extra libraries).
 * <p>
 * Images referenced by the HTML are only loaded if they use an allowed URL scheme
 * (default http, https) and if external resources are enabled. Content given as a URL
 * is loaded with timeouts and a size limit (see {@link HtmlUrlLoader}).
 * <p>
 * Elements filled with the Chrome renderer ({@link #PARAMETER_RENDERER} = {@code chrome}) are
 * rendered with {@link ChromeHtmlRenderer}: a screenshot of their part of the document, at the
 * resolution {@link #PARAMETER_IMAGE_DPI}. If Chrome is not available at export time, Swing is used.
 */
public class DefaultHtmlPrintElement implements HtmlPrintElement
{
	private static final Log log = LogFactory.getLog(DefaultHtmlPrintElement.class);

	@Override
	public JRPrintImage createImageFromElement(JRGenericPrintElement element)
	{
		return createImageFromElement(null, element, false);
	}

	@Override
	public JRPrintImage createImageFromElement(JasperReportsContext jasperReportsContext,
			JRGenericPrintElement element, boolean raster)
	{
		JasperReportsContext context = HtmlPrintElement.context(jasperReportsContext);

		if (HtmlComponentProperties.RENDERER_CHROME.equals(element.getParameterValue(PARAMETER_RENDERER)))
		{
			JRPrintImage chromeImage = createChromeImage(context, element);
			if (chromeImage != null)
			{
				return chromeImage;
			}
		}

		ScaleImageEnum scaleType = ScaleImageEnum.getByName((String) element.getParameterValue(PARAMETER_SCALE_TYPE));
		HorizontalImageAlignEnum horizontalAlign = HorizontalImageAlignEnum.getByName((String) element.getParameterValue(PARAMETER_HORIZONTAL_ALIGN));
		VerticalImageAlignEnum verticalAlign = VerticalImageAlignEnum.getByName((String) element.getParameterValue(PARAMETER_VERTICAL_ALIGN));

		JRBasePrintImage printImage = new JRBasePrintImage(element.getDefaultStyleProvider());
		printImage.setX(element.getX());
		printImage.setY(element.getY());
		printImage.setWidth(element.getWidth());
		printImage.setHeight(element.getHeight());
		printImage.setScaleImage(scaleType == null ? ScaleImageEnum.RETAIN_SHAPE : scaleType);
		printImage.setHorizontalImageAlign(horizontalAlign == null ? HorizontalImageAlignEnum.LEFT : horizontalAlign);
		printImage.setVerticalImageAlign(verticalAlign == null ? VerticalImageAlignEnum.MIDDLE : verticalAlign);
		printImage.setStyle(element.getStyle());
		printImage.setMode(element.getMode());
		printImage.setBackcolor(element.getBackcolor());
		printImage.setForecolor(element.getForecolor());

		JEditorPane editorPane = createEditorPane(context, element, true);
		Object dpi = element.getParameterValue(PARAMETER_IMAGE_DPI);
		if (raster && dpi instanceof Integer && ((Integer) dpi) > 0)
		{
			printImage.setRenderer(SimpleDataRenderer.getInstance(toPng(editorPane, ((Integer) dpi) / 72d)));
		}
		else
		{
			printImage.setRenderer(new AwtComponentRendererImpl(editorPane));
		}
		return printImage;
	}

	/**
	 * Renders the part of the element with Chrome; returns null if Chrome is not available or fails.
	 */
	protected JRPrintImage createChromeImage(JasperReportsContext context, JRGenericPrintElement element)
	{
		ChromeHtmlRenderer renderer = ChromeHtmlRenderer.getInstance(context);
		if (renderer == null)
		{
			return null;
		}
		try
		{
			Object dpiValue = element.getParameterValue(PARAMETER_IMAGE_DPI);
			int dpi = dpiValue instanceof Integer && ((Integer) dpiValue) > 0
					? (Integer) dpiValue : HtmlComponentProperties.DEFAULT_IMAGE_DPI;
			Object partY = element.getParameterValue(PARAMETER_PART_Y);
			Object external = element.getParameterValue(PARAMETER_EXTERNAL_RESOURCES);
			String content = (String) element.getParameterValue(PARAMETER_HTML_CONTENT);
			String url = (String) element.getParameterValue(PARAMETER_HTML_URL);
			String allowedSchemes = (String) element.getParameterValue(PARAMETER_ALLOWED_URL_SCHEMES);
			if (content == null && url != null)
			{
				content = HtmlUrlLoader.loadText(context, new URL(url), allowedSchemes);
			}
			byte[] png = renderer.screenshot(
					content,
					false,
					(String) element.getParameterValue(PARAMETER_HTML_URL),
					element.getWidth(),
					partY instanceof Integer ? (Integer) partY : 0,
					element.getHeight(),
					dpi / 72d,
					Boolean.TRUE.equals(element.getParameterValue(PARAMETER_ALLOW_JAVASCRIPT)),
					allowedSchemes,
					!(external instanceof Boolean) || (Boolean) external);

			JRBasePrintImage printImage = new JRBasePrintImage(element.getDefaultStyleProvider());
			printImage.setX(element.getX());
			printImage.setY(element.getY());
			printImage.setWidth(element.getWidth());
			printImage.setHeight(element.getHeight());
			printImage.setScaleImage(ScaleImageEnum.FILL_FRAME);
			printImage.setHorizontalImageAlign(HorizontalImageAlignEnum.LEFT);
			printImage.setVerticalImageAlign(VerticalImageAlignEnum.TOP);
			printImage.setStyle(element.getStyle());
			printImage.setMode(element.getMode());
			printImage.setBackcolor(element.getBackcolor());
			printImage.setForecolor(element.getForecolor());
			printImage.setRenderer(SimpleDataRenderer.getInstance(png));
			return printImage;
		}
		catch (RuntimeException | IOException e)
		{
			if (log.isWarnEnabled())
			{
				log.warn("HTML component: Chrome rendering failed, using Swing", e);
			}
			return null;
		}
	}

	@Override
	public JRPrintImage createImageFromComponentElement(JRComponentElement componentElement) throws JRException
	{
		HtmlComponent html = (HtmlComponent) componentElement.getComponent();

		String htmlContent = "";
		if (html.getContentExpression() != null)
		{
			htmlContent = JRExpressionUtil.getExpressionText(html.getContentExpression());
		}

		JRBasePrintImage printImage = new JRBasePrintImage(componentElement.getDefaultStyleProvider());
		printImage.setX(componentElement.getX());
		printImage.setY(componentElement.getY());
		printImage.setWidth(componentElement.getWidth());
		printImage.setHeight(componentElement.getHeight());
		printImage.setScaleImage(html.getScaleType());
		printImage.setHorizontalImageAlign(html.getHorizontalImageAlign());
		printImage.setVerticalImageAlign(html.getVerticalImageAlign());
		printImage.setStyle(componentElement.getStyle());
		printImage.setMode(componentElement.getMode());
		printImage.setBackcolor(componentElement.getBackcolor());
		printImage.setForecolor(componentElement.getForecolor());
		// design preview: the expression text is shown, no external resources are loaded
		JEditorPane editorPane = newEditorPane(HtmlComponentProperties.DEFAULT_ALLOWED_URL_SCHEMES, false);
		editorPane.setText(htmlContent);
		editorPane.setSize(editorPane.getPreferredSize());
		printImage.setRenderer(new AwtComponentRendererImpl(editorPane));
		return printImage;
	}

	@Override
	public Dimension getComputedSize(JRGenericPrintElement element)
	{
		return getComputedSize(null, element);
	}

	@Override
	public Dimension getComputedSize(JasperReportsContext jasperReportsContext, JRGenericPrintElement element)
	{
		return createEditorPane(HtmlPrintElement.context(jasperReportsContext), element, false).getPreferredSize();
	}

	/**
	 * Creates the editor pane with the HTML of the element (or the content of its URL).
	 */
	protected JEditorPane createEditorPane(JasperReportsContext context, JRGenericPrintElement element, boolean resize)
	{
		String allowedSchemes = (String) element.getParameterValue(PARAMETER_ALLOWED_URL_SCHEMES);
		Object external = element.getParameterValue(PARAMETER_EXTERNAL_RESOURCES);
		boolean externalResources = !(external instanceof Boolean) || (Boolean) external;

		JEditorPane editorPane = newEditorPane(allowedSchemes, externalResources);

		String htmlContent = (String) element.getParameterValue(PARAMETER_HTML_CONTENT);
		String htmlUrl = (String) element.getParameterValue(PARAMETER_HTML_URL);
		if (htmlUrl != null)
		{
			htmlContent = null;
			try
			{
				URL url = new URL(htmlUrl);
				htmlContent = HtmlUrlLoader.loadText(context, url, allowedSchemes);
				Document document = editorPane.getDocument();
				if (htmlContent != null && document instanceof HTMLDocument)
				{
					// relative links and images are resolved against the page URL
					((HTMLDocument) document).setBase(url);
				}
			}
			catch (IOException e)
			{
				htmlContent = null;
			}
		}

		editorPane.setText(htmlContent == null ? "" : htmlContent);
		if (resize)
		{
			editorPane.setSize(editorPane.getPreferredSize());
		}
		return editorPane;
	}

	protected JEditorPane newEditorPane(String allowedSchemes, boolean externalResources)
	{
		JEditorPane editorPane = new JEditorPane();
		editorPane.setEditorKitForContentType("text/html", new SecureImageLoaderKit(allowedSchemes, externalResources));
		editorPane.setContentType("text/html");
		editorPane.setBorder(null);
		return editorPane;
	}

	/**
	 * Paints the editor pane in a PNG image at the given scale (dpi / 72).
	 */
	protected byte[] toPng(JEditorPane editorPane, double scale)
	{
		Dimension size = editorPane.getPreferredSize();
		editorPane.setSize(size);
		int width = Math.max(1, (int) Math.ceil(size.width * scale));
		int height = Math.max(1, (int) Math.ceil(size.height * scale));
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try
		{
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g.scale(scale, scale);
			editorPane.setOpaque(false);
			editorPane.paint(g);
		}
		finally
		{
			g.dispose();
		}
		try
		{
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			ImageIO.write(image, "png", out);
			return out.toByteArray();
		}
		catch (IOException e)
		{
			throw new JRRuntimeException(e);
		}
	}

	/** Document property: allowed URL schemes for images. */
	public static final String DOCUMENT_PROPERTY_ALLOWED_SCHEMES = "net.sf.jasperreports.html.component.allowedSchemes";
	/** Document property: whether external resources may be loaded (Boolean). */
	public static final String DOCUMENT_PROPERTY_EXTERNAL_RESOURCES = "net.sf.jasperreports.html.component.externalResources";

	/**
	 * HTML editor kit that loads images synchronously (so they are present when painting)
	 * and only from allowed URL schemes. The settings are stored on the document, which is
	 * created before the views.
	 */
	public static class SecureImageLoaderKit extends HTMLEditorKit
	{
		private static final long serialVersionUID = 1L;

		private final String allowedSchemes;
		private final boolean externalResources;

		public SecureImageLoaderKit(String allowedSchemes, boolean externalResources)
		{
			this.allowedSchemes = allowedSchemes;
			this.externalResources = externalResources;
		}

		@Override
		public Document createDefaultDocument()
		{
			Document document = super.createDefaultDocument();
			document.putProperty(DOCUMENT_PROPERTY_ALLOWED_SCHEMES,
					allowedSchemes == null ? HtmlComponentProperties.DEFAULT_ALLOWED_URL_SCHEMES : allowedSchemes);
			document.putProperty(DOCUMENT_PROPERTY_EXTERNAL_RESOURCES, externalResources);
			return document;
		}

		@Override
		public ViewFactory getViewFactory()
		{
			return new HTMLFactory()
			{
				@Override
				public View create(Element elem)
				{
					View view = super.create(elem);
					if (view instanceof ImageView)
					{
						ImageView imageView = new SecureImageView(elem);
						imageView.setLoadsSynchronously(true);
						return imageView;
					}
					return view;
				}
			};
		}
	}

	/**
	 * Image view that only loads images from allowed URL schemes, when external resources are enabled.
	 */
	public static class SecureImageView extends ImageView
	{
		public SecureImageView(Element elem)
		{
			super(elem);
		}

		@Override
		public URL getImageURL()
		{
			URL url = super.getImageURL();
			Document document = getElement().getDocument();
			Object external = document.getProperty(DOCUMENT_PROPERTY_EXTERNAL_RESOURCES);
			Object schemes = document.getProperty(DOCUMENT_PROPERTY_ALLOWED_SCHEMES);
			if (url == null || !Boolean.TRUE.equals(external)
					|| !HtmlUrlLoader.isAllowed(url, schemes instanceof String ? (String) schemes : null))
			{
				return null;
			}
			return url;
		}
	}
}
