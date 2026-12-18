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
package net.sf.jasperreports.components.html.export;

import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import net.sf.jasperreports.components.html.HtmlComponentMode;
import net.sf.jasperreports.components.html.HtmlComponentProperties;
import net.sf.jasperreports.components.html.util.ChromeHtmlRenderer;
import net.sf.jasperreports.components.html.util.HtmlDocumentBuilder;
import net.sf.jasperreports.components.html.util.HtmlPrintElement;
import net.sf.jasperreports.components.html.util.HtmlUrlLoader;
import net.sf.jasperreports.engine.JRGenericPrintElement;
import net.sf.jasperreports.engine.JasperReportsContext;
import net.sf.jasperreports.engine.export.GenericElementHtmlHandler;
import net.sf.jasperreports.engine.export.JRHtmlExporterContext;
import net.sf.jasperreports.engine.type.ModeEnum;
import net.sf.jasperreports.engine.util.JRColorUtil;

/**
 * HTML export handler.
 * <p>
 * By default ({@link HtmlComponentProperties#PROPERTY_HTML_EXPORT} = {@code iframe}) the HTML
 * content is written into a sandboxed {@code <iframe>} with a {@code data:} URL, in a box with
 * the size of the element. The iframe has its own (opaque) origin: the content cannot access the
 * page, its cookies or its scripts, and it does not inherit the CSS of the page. JavaScript only
 * runs if {@link HtmlComponentProperties#PROPERTY_ALLOW_JAVASCRIPT} is true, and then still inside
 * the isolated iframe. When the content is a URL, the iframe loads that URL in the browser.
 * <p>
 * In JasperReports Server, {@code iframe} must be added to the XSS tag white list
 * ({@code xss.soft.html.escape.tag.whitelist=+iframe} in {@code security-config.properties}).
 * <p>
 * With {@code div}, the HTML is written directly into the page, as in JasperReports 6; the box
 * then resets the inherited text styles (font size, line height, white space, text alignment),
 * so that the CSS of the host page does not hide the content.
 * <p>
 * For a part of a multi-page element (Chrome renderer), the iframe shows the same part of the
 * document as the PDF and image exports.
 * <p>
 * Content from a URL is loaded on the server and given to the iframe (rendered by Chrome when
 * available), because many sites refuse to be shown in a frame of another site.
 */
public class HtmlElementHtmlHandler implements GenericElementHtmlHandler
{
	private static final Log log = LogFactory.getLog(HtmlElementHtmlHandler.class);

	private static final HtmlElementHtmlHandler INSTANCE = new HtmlElementHtmlHandler();

	public static HtmlElementHtmlHandler getInstance()
	{
		return INSTANCE;
	}

	@Override
	public String getHtmlFragment(JRHtmlExporterContext exporterContext, JRGenericPrintElement element)
	{
		String htmlExport = (String) element.getParameterValue(HtmlPrintElement.PARAMETER_HTML_EXPORT);
		if (HtmlComponentProperties.HTML_EXPORT_DIV.equals(htmlExport))
		{
			return getDivFragment(element);
		}
		return getIframeFragment(exporterContext, element);
	}

	protected String getIframeFragment(JRHtmlExporterContext exporterContext, JRGenericPrintElement element)
	{
		boolean allowJavascript = Boolean.TRUE.equals(element.getParameterValue(HtmlPrintElement.PARAMETER_ALLOW_JAVASCRIPT));

		String htmlContent = (String) element.getParameterValue(HtmlPrintElement.PARAMETER_HTML_CONTENT);
		String htmlUrl = (String) element.getParameterValue(HtmlPrintElement.PARAMETER_HTML_URL);
		Object partY = element.getParameterValue(HtmlPrintElement.PARAMETER_PART_Y);

		String src = null;
		boolean rendered = false;
		if (htmlUrl != null && htmlContent == null)
		{
			String allowedSchemes = (String) element.getParameterValue(HtmlPrintElement.PARAMETER_ALLOWED_URL_SCHEMES);
			try
			{
				URL url = new URL(htmlUrl);
				if (HtmlUrlLoader.isAllowed(url, allowedSchemes))
				{
					htmlContent = loadUrlContent(exporterContext, element, url, allowedSchemes, allowJavascript);
					rendered = htmlContent != null;
					if (htmlContent == null)
					{
						// the server could not load the page: let the browser try (works if the site allows frames)
						src = htmlUrl;
					}
				}
			}
			catch (MalformedURLException e)
			{
				src = null;
			}
		}
		if (src == null)
		{
			boolean legacy = HtmlComponentMode.LEGACY.getName().equals(
					element.getParameterValue(HtmlPrintElement.PARAMETER_MODE));
			// same document as the one rendered by Chrome; a part of a multi-page element is shifted up
			String document = HtmlDocumentBuilder.build(htmlContent, legacy,
					partY instanceof Integer ? (Integer) partY : null,
					htmlContent != null && !rendered ? htmlUrl : null, null);
			src = "data:text/html;charset=utf-8;base64,"
					+ Base64.getEncoder().encodeToString(document.getBytes(StandardCharsets.UTF_8));
		}

		StringBuilder fragment = new StringBuilder(256);
		appendBoxStart(fragment, element);
		fragment.append("'>");
		fragment.append("<iframe sandbox=\"").append(allowJavascript ? "allow-scripts " : "")
				.append("allow-popups allow-popups-to-escape-sandbox\" referrerpolicy=\"no-referrer\"")
				.append(" style=\"border:0;margin:0;padding:0;display:block;width:100%;height:100%;\"")
				.append(" src=\"").append(HtmlDocumentBuilder.escapeAttribute(src)).append("\"></iframe>");
		fragment.append("</div>");
		return fragment.toString();
	}

	/**
	 * Loads the content of a URL on the server, for the HTML export. Many sites refuse to be shown
	 * in a frame of another site (X-Frame-Options, CSP frame-ancestors), so the browser receives the
	 * content instead of a link to the site.
	 * <p>
	 * With the Chrome renderer, the page is rendered by Chrome (its JavaScript runs if allowed) and
	 * the resulting HTML is used: the same content as in the PDF and image exports. Otherwise the
	 * HTML of the page is used as it is, with a {@code <base>} for its relative links and images.
	 *
	 * @return the content, or null if the server could not load the URL
	 */
	protected String loadUrlContent(JRHtmlExporterContext exporterContext, JRGenericPrintElement element,
			URL url, String allowedSchemes, boolean allowJavascript)
	{
		JasperReportsContext context = exporterContext.getJasperReportsContext();
		String content;
		try
		{
			content = HtmlUrlLoader.loadText(context, url, allowedSchemes);
		}
		catch (RuntimeException e)
		{
			if (log.isWarnEnabled())
			{
				log.warn("HTML component: could not load " + url + " for the HTML export", e);
			}
			return null;
		}
		if (content == null)
		{
			return null;
		}

		if (HtmlComponentProperties.RENDERER_CHROME.equals(element.getParameterValue(HtmlPrintElement.PARAMETER_RENDERER)))
		{
			ChromeHtmlRenderer renderer = ChromeHtmlRenderer.getInstance(context);
			if (renderer != null)
			{
				try
				{
					Object external = element.getParameterValue(HtmlPrintElement.PARAMETER_EXTERNAL_RESOURCES);
					return renderer.renderDom(content, url.toString(), element.getWidth(), allowJavascript,
							allowedSchemes, !(external instanceof Boolean) || (Boolean) external);
				}
				catch (RuntimeException e)
				{
					if (log.isWarnEnabled())
					{
						log.warn("HTML component: Chrome could not render " + url + ", using the page HTML", e);
					}
				}
			}
		}
		// without Chrome: the HTML of the page, with a <base> for its relative links and images
		return HtmlDocumentBuilder.build(content, false, null, url.toString(), null);
	}

	protected String getDivFragment(JRGenericPrintElement element)
	{
		String htmlContent = (String) element.getParameterValue(HtmlPrintElement.PARAMETER_HTML_CONTENT);

		StringBuilder fragment = new StringBuilder(128);
		appendBoxStart(fragment, element);
		// The report viewer of JasperReports Server (and other host pages) may set
		// font-size:0 on the report table; reset the inherited text styles so that
		// the embedded HTML is rendered with the browser defaults.
		fragment.append("font-size:initial;line-height:normal;white-space:normal;text-align:left;'>");
		if (htmlContent != null)
		{
			fragment.append(htmlContent);
		}
		fragment.append("</div>");
		return fragment.toString();
	}

	/**
	 * Starts the box with the size of the element; the style attribute is left open.
	 */
	protected void appendBoxStart(StringBuilder fragment, JRGenericPrintElement element)
	{
		fragment.append("<div style='width:").append(element.getWidth())
				.append("px;height:").append(element.getHeight()).append("px;");
		if (element.getMode() == ModeEnum.OPAQUE && element.getBackcolor() != null)
		{
			fragment.append("background-color: #");
			fragment.append(JRColorUtil.getColorHexa(element.getBackcolor()));
			fragment.append("; ");
		}
		fragment.append("overflow:hidden;");
	}

	@Override
	public boolean toExport(JRGenericPrintElement element)
	{
		return true;
	}
}
