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
package net.sf.jasperreports.components.html;

import java.awt.Dimension;
import java.net.URL;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import net.sf.jasperreports.components.html.util.ChromeHtmlRenderer;
import net.sf.jasperreports.components.html.util.HtmlPrintElement;
import net.sf.jasperreports.components.html.util.HtmlPrintElementUtils;
import net.sf.jasperreports.components.html.util.HtmlUrlLoader;
import net.sf.jasperreports.engine.JRComponentElement;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRGenericElementType;
import net.sf.jasperreports.engine.JRGenericPrintElement;
import net.sf.jasperreports.engine.JRPrintElement;
import net.sf.jasperreports.engine.JRPropertiesHolder;
import net.sf.jasperreports.engine.JRPropertiesUtil;
import net.sf.jasperreports.engine.JRRuntimeException;
import net.sf.jasperreports.engine.component.BaseFillComponent;
import net.sf.jasperreports.engine.component.FillPrepareResult;
import net.sf.jasperreports.engine.fill.JRTemplateGenericElement;
import net.sf.jasperreports.engine.fill.JRTemplateGenericPrintElement;
import net.sf.jasperreports.engine.type.EvaluationTimeEnum;
import net.sf.jasperreports.engine.type.ScaleImageEnum;

/**
 * Fill component for the {@link HtmlComponent}.
 * <p>
 * Produces a generic print element of type {@link HtmlElementHandlerBundle#NAME}
 * (namespace {@link HtmlElementHandlerBundle#NAMESPACE}), which is rendered by the
 * export handlers registered in {@link HtmlElementHandlerBundle}.
 * The HTML is rendered in a fixed box, as in JasperReports 6.
 * <p>
 * The mode ({@link HtmlComponentMode}) and the options are read from the properties
 * of the component element, the report and the global configuration
 * (see {@link HtmlComponentProperties}). In {@link HtmlComponentMode#PRO} mode the
 * content is filtered like in the Jaspersoft Pro HTML component
 * (see {@link HtmlContentSanitizer}); a content expression returning a {@link URL}
 * is rendered from that URL.
 * <p>
 * In {@link HtmlComponentMode#PRO} mode, when Chrome headless is available (see
 * {@link HtmlComponentProperties#PROPERTY_RENDERER}), the content is measured with Chrome and
 * the element stretches to the height of the content, flowing over several pages; the content
 * is cut between text lines, never through a line or an image.
 */
public class HtmlComponentFill extends BaseFillComponent
{
	private static final Log log = LogFactory.getLog(HtmlComponentFill.class);

	/** Below this available height, a part that cannot be cut cleanly is moved to the next page. */
	private static final int MIN_PART_HEIGHT = 40;

	public static final JRGenericElementType HTML_COMPONENT_PRINT_TYPE =
		new JRGenericElementType(HtmlElementHandlerBundle.NAMESPACE, HtmlElementHandlerBundle.NAME);

	private final HtmlComponent htmlComponent;

	private String htmlContent;
	private String htmlUrl;
	private Settings settings;
	private ChromeHtmlRenderer.Measurement measurement;
	private int partStart;
	private int nextPartStart;
	private JRTemplateGenericElement template;
	private JRTemplateGenericPrintElement printElement;
	private boolean hasOverflowed;

	public HtmlComponentFill(HtmlComponent htmlComponent)
	{
		this.htmlComponent = htmlComponent;
	}

	protected HtmlComponent getHtmlComponent()
	{
		return htmlComponent;
	}

	protected boolean isEvaluateNow()
	{
		return htmlComponent.getEvaluationTime() == null
				|| htmlComponent.getEvaluationTime() == EvaluationTimeEnum.NOW;
	}

	@Override
	public void evaluate(byte evaluation) throws JRException
	{
		if (isEvaluateNow())
		{
			hasOverflowed = false;
			measurement = null;
			partStart = 0;
			nextPartStart = 0;
			evaluateHtmlComponent(evaluation);
		}
	}

	protected void evaluateHtmlComponent(byte evaluation) throws JRException
	{
		Settings settings = getSettings();
		Object value = fillContext.evaluate(htmlComponent.getContentExpression(), evaluation);

		htmlUrl = null;
		htmlContent = null;
		if (value instanceof URL)
		{
			// same as the Pro component: a java.net.URL value is rendered from that URL
			htmlUrl = value.toString();
		}
		else if (value instanceof String)
		{
			htmlContent = (String) value;
		}
		else if (value != null && settings.mode == HtmlComponentMode.LEGACY)
		{
			htmlContent = value.toString();
		}

		htmlContent = HtmlContentSanitizer.sanitize(htmlContent,
				settings.mode == HtmlComponentMode.PRO && !settings.allowJavascript,
				settings.allowedElements, settings.policyFactoryProvider);
	}

	/**
	 * Reads the mode and the options once per fill (element, report, global configuration).
	 */
	protected Settings getSettings()
	{
		if (settings == null)
		{
			JRPropertiesUtil propertiesUtil = fillContext.getFiller().getPropertiesUtil();
			JRPropertiesHolder[] holders = new JRPropertiesHolder[] {
					fillContext.getComponentElement(), fillContext.getFiller().getMainDataset()};

			Settings s = new Settings();
			s.mode = HtmlComponentMode.byName(
					HtmlComponentProperties.getProperty(propertiesUtil, HtmlComponentProperties.PROPERTY_MODE, holders));
			s.allowJavascript = HtmlComponentProperties.getBooleanProperty(propertiesUtil,
					HtmlComponentProperties.PROPERTY_ALLOW_JAVASCRIPT, false, holders);
			s.allowedElements = HtmlComponentProperties.getProperty(propertiesUtil,
					HtmlComponentProperties.PROPERTY_ALLOWED_ELEMENTS, holders);
			s.policyFactoryProvider = HtmlComponentProperties.getProperty(propertiesUtil,
					HtmlComponentProperties.PROPERTY_POLICY_FACTORY_PROVIDER, holders);
			s.imageDpi = s.mode == HtmlComponentMode.PRO
					? HtmlComponentProperties.getIntegerProperty(propertiesUtil,
							HtmlComponentProperties.PROPERTY_IMAGE_DPI, HtmlComponentProperties.DEFAULT_IMAGE_DPI, holders)
					: null;
			String htmlExport = HtmlComponentProperties.getProperty(propertiesUtil,
					HtmlComponentProperties.PROPERTY_HTML_EXPORT, holders);
			s.htmlExport = HtmlComponentProperties.HTML_EXPORT_DIV.equalsIgnoreCase(htmlExport)
					? HtmlComponentProperties.HTML_EXPORT_DIV : HtmlComponentProperties.HTML_EXPORT_IFRAME;
			String schemes = HtmlComponentProperties.getProperty(propertiesUtil,
					HtmlComponentProperties.PROPERTY_ALLOWED_URL_SCHEMES, holders);
			s.allowedUrlSchemes = schemes == null ? HtmlComponentProperties.DEFAULT_ALLOWED_URL_SCHEMES : schemes;
			s.externalResources = HtmlComponentProperties.getBooleanProperty(propertiesUtil,
					HtmlComponentProperties.PROPERTY_EXTERNAL_RESOURCES, true, holders);
			if (s.mode == HtmlComponentMode.PRO)
			{
				String renderer = HtmlComponentProperties.getProperty(propertiesUtil,
						HtmlComponentProperties.PROPERTY_RENDERER, holders);
				if (!HtmlComponentProperties.RENDERER_SWING.equalsIgnoreCase(renderer))
				{
					s.chromeRenderer = ChromeHtmlRenderer.getInstance(fillContext.getFiller().getJasperReportsContext());
					s.chrome = s.chromeRenderer != null;
					s.pdfVector = HtmlComponentProperties.getBooleanProperty(propertiesUtil,
							HtmlComponentProperties.PROPERTY_PDF_VECTOR, true, holders);
					if (!s.chrome && HtmlComponentProperties.RENDERER_CHROME.equalsIgnoreCase(renderer) && log.isWarnEnabled())
					{
						log.warn("HTML component: Chrome renderer requested but no Chrome executable found; using Swing");
					}
				}
			}
			settings = s;
		}
		return settings;
	}

	@Override
	public JRPrintElement fill()
	{
		printElement.setY(fillContext.getElementPrintY());
		// the next part (if any) starts where this one ends
		partStart = nextPartStart;
		return printElement;
	}

	@Override
	public FillPrepareResult prepare(int availableHeight)
	{
		FillPrepareResult result = null;
		JRComponentElement element = fillContext.getComponentElement();

		if (template == null)
		{
			template = new JRTemplateGenericElement(
					fillContext.getElementOrigin(),
					fillContext.getDefaultStyleProvider(),
					HTML_COMPONENT_PRINT_TYPE);
			JRComponentElement componentElement = htmlComponent.getContext().getComponentElement();
			template.setMode(componentElement.getMode());
			template.setBackcolor(componentElement.getBackcolor());
			template.setForecolor(componentElement.getForecolor());
			template = deduplicate(template);
		}

		printElement = new JRTemplateGenericPrintElement(template, printElementOriginator);
		printElement.setUUID(element.getUUID());
		printElement.setX(element.getX());
		printElement.setWidth(element.getWidth());
		printElement.setHeight(element.getHeight());

		if (isEvaluateNow())
		{
			copy(printElement);
		}
		else
		{
			fillContext.registerDelayedEvaluation(printElement,
					htmlComponent.getEvaluationTime(), htmlComponent.getEvaluationGroup());
		}

		if (getSettings().chrome && isEvaluateNow())
		{
			FillPrepareResult chromeResult = prepareChromePart(element, availableHeight);
			if (chromeResult != null)
			{
				return chromeResult;
			}
		}

		ScaleImageEnum scaleType = htmlComponent.getScaleType();
		if (isEvaluateNow()
				&& (scaleType == ScaleImageEnum.REAL_SIZE || scaleType == ScaleImageEnum.REAL_HEIGHT))
		{
			Dimension realSize = computeSizeOfPrintElement(printElement);
			int realHeight = realSize.height;
			int realWidth = realSize.width;
			int imageWidth = realWidth;
			int imageHeight = realHeight;

			if (realWidth > element.getWidth())
			{
				double wRatio = ((double) element.getWidth()) / realWidth;
				imageHeight = (int) (wRatio * realHeight);
				imageWidth = element.getWidth();
			}

			int printElementHeight = Math.max(imageHeight, element.getHeight());

			if (imageHeight <= availableHeight)
			{
				result = FillPrepareResult.printStretch(imageHeight, false);
			}
			else
			{
				if (hasOverflowed)
				{
					result = FillPrepareResult.printStretch(availableHeight, false);
					if (scaleType == ScaleImageEnum.REAL_SIZE)
					{
						printElement.setWidth(imageWidth);
					}
					else
					{
						printElement.setWidth(element.getWidth());
					}
					printElement.setHeight(availableHeight);
					printElement.setParameterValue(HtmlPrintElement.BUILTIN_PARAMETER_HAS_OVERFLOWED, Boolean.TRUE);
				}
				else
				{
					result = FillPrepareResult.noPrintOverflow(printElementHeight);
					hasOverflowed = true;
				}
			}
		}
		else
		{
			result = FillPrepareResult.PRINT_NO_STRETCH;
		}

		return result;
	}

	/**
	 * Prepares the current part of the content rendered with Chrome: the element stretches to the
	 * height of the content; if the content does not fit in the available height, it is cut at the
	 * last position between two text lines and continues on the next page.
	 *
	 * @return the prepare result, or null if Chrome could not measure the content (box rendering is used)
	 */
	protected FillPrepareResult prepareChromePart(JRComponentElement element, int availableHeight)
	{
		Settings settings = getSettings();
		if (measurement == null)
		{
			try
			{
				String content = htmlContent;
				if (content == null && htmlUrl != null)
				{
					// content of the URL, loaded with the URL security checks
					content = HtmlUrlLoader.loadText(fillContext.getFiller().getJasperReportsContext(),
							new URL(htmlUrl), settings.allowedUrlSchemes);
				}
				measurement = settings.chromeRenderer.measure(content, false, htmlUrl, element.getWidth(),
						settings.allowJavascript, settings.allowedUrlSchemes, settings.externalResources);
			}
			catch (RuntimeException | java.io.IOException e)
			{
				if (log.isWarnEnabled())
				{
					log.warn("HTML component: Chrome could not measure the content, using box rendering", e);
				}
				return null;
			}
		}

		int documentHeight = Math.max(1, measurement.getHeight());
		int remaining = documentHeight - partStart;
		printElement.setParameterValue(HtmlPrintElement.PARAMETER_PART_Y, partStart);

		if (remaining <= availableHeight)
		{
			int height = partStart == 0 ? Math.max(remaining, element.getHeight()) : remaining;
			printElement.setHeight(height);
			nextPartStart = documentHeight;
			return FillPrepareResult.printStretch(height, false);
		}

		int cut = measurement.findBreak(partStart, partStart + availableHeight);
		if (cut <= partStart)
		{
			if (availableHeight < MIN_PART_HEIGHT)
			{
				// not enough room for a clean cut on this page: continue on the next page
				nextPartStart = partStart;
				return FillPrepareResult.noPrintOverflow(availableHeight);
			}
			// a single line or image taller than the page: cut it
			cut = partStart + availableHeight;
		}
		int height = cut - partStart;
		printElement.setHeight(height);
		nextPartStart = cut;
		return FillPrepareResult.printStretch(height, true);
	}

	@Override
	public void rewind()
	{
		super.rewind();
		measurement = null;
		partStart = 0;
		nextPartStart = 0;
	}

	private Dimension computeSizeOfPrintElement(JRTemplateGenericPrintElement printElement)
	{
		try
		{
			HtmlPrintElement htmlPrintElement = HtmlPrintElementUtils.getHtmlPrintElement(
					fillContext.getFiller().getJasperReportsContext());
			return htmlPrintElement.getComputedSize(fillContext.getFiller().getJasperReportsContext(), printElement);
		}
		catch (JRException e)
		{
			throw new JRRuntimeException(e);
		}
	}

	@Override
	public void evaluateDelayedElement(JRPrintElement element, byte evaluation) throws JRException
	{
		evaluateHtmlComponent(evaluation);
		copy((JRGenericPrintElement) element);
	}

	protected void copy(JRGenericPrintElement printElement)
	{
		Settings settings = getSettings();
		printElement.setParameterValue(HtmlPrintElement.PARAMETER_HTML_CONTENT, htmlContent);
		printElement.setParameterValue(HtmlPrintElement.PARAMETER_HTML_URL, htmlUrl);
		printElement.setParameterValue(HtmlPrintElement.PARAMETER_MODE, settings.mode.getName());
		printElement.setParameterValue(HtmlPrintElement.PARAMETER_ALLOW_JAVASCRIPT, settings.allowJavascript);
		printElement.setParameterValue(HtmlPrintElement.PARAMETER_IMAGE_DPI, settings.imageDpi);
		printElement.setParameterValue(HtmlPrintElement.PARAMETER_HTML_EXPORT, settings.htmlExport);
		printElement.setParameterValue(HtmlPrintElement.PARAMETER_ALLOWED_URL_SCHEMES, settings.allowedUrlSchemes);
		printElement.setParameterValue(HtmlPrintElement.PARAMETER_EXTERNAL_RESOURCES, settings.externalResources);
		printElement.setParameterValue(HtmlPrintElement.PARAMETER_RENDERER,
				settings.chrome ? HtmlComponentProperties.RENDERER_CHROME : HtmlComponentProperties.RENDERER_SWING);
		printElement.setParameterValue(HtmlPrintElement.PARAMETER_PDF_VECTOR, settings.chrome && settings.pdfVector);
		printElement.setParameterValue(HtmlPrintElement.PARAMETER_SCALE_TYPE,
				htmlComponent.getScaleType() == null ? null : htmlComponent.getScaleType().getName());
		printElement.setParameterValue(HtmlPrintElement.PARAMETER_HORIZONTAL_ALIGN,
				htmlComponent.getHorizontalImageAlign() == null ? null : htmlComponent.getHorizontalImageAlign().getName());
		printElement.setParameterValue(HtmlPrintElement.PARAMETER_VERTICAL_ALIGN,
				htmlComponent.getVerticalImageAlign() == null ? null : htmlComponent.getVerticalImageAlign().getName());
		printElement.setParameterValue(HtmlPrintElement.PARAMETER_CLIP_ON_OVERFLOW, htmlComponent.getClipOnOverflow());
	}

	/**
	 * Mode and options of the component for the current fill.
	 */
	protected static class Settings
	{
		protected HtmlComponentMode mode;
		protected boolean allowJavascript;
		protected String allowedElements;
		protected String policyFactoryProvider;
		protected Integer imageDpi;
		protected String htmlExport;
		protected String allowedUrlSchemes;
		protected boolean externalResources;
		protected boolean chrome;
		protected boolean pdfVector;
		protected ChromeHtmlRenderer chromeRenderer;
	}
}
