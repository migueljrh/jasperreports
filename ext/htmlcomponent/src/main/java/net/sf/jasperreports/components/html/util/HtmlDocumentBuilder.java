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

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds the complete HTML document of an HTML element, the same way for the HTML export
 * (iframe) and for the Chrome renderer, so that both show the same layout.
 */
public final class HtmlDocumentBuilder
{
	private static final Pattern HEAD_START = Pattern.compile("<head\\b[^>]*>", Pattern.CASE_INSENSITIVE);
	private static final Pattern HTML_START = Pattern.compile("<html\\b[^>]*>", Pattern.CASE_INSENSITIVE);

	private HtmlDocumentBuilder()
	{
	}

	/**
	 * @param content the HTML content (fragment or complete document), may be null
	 * @param legacy legacy mode: the body margin is removed (placement of the JasperReports 6 div)
	 * @param offsetY if not null, the document is shifted up by this many pixels (part of a multi-page element)
	 * @param baseUrl if not null, base URL for relative links and images
	 * @param headExtra additional markup for the head (security policy, scripts), may be null
	 */
	public static String build(String content, boolean legacy, Integer offsetY, String baseUrl, String headExtra)
	{
		StringBuilder head = new StringBuilder(256);
		head.append("<meta charset=\"utf-8\">");
		if (headExtra != null)
		{
			head.append(headExtra);
		}
		if (baseUrl != null)
		{
			head.append("<base href=\"").append(escapeAttribute(baseUrl)).append("\">");
		}
		head.append("<style>html,body{overflow:hidden;}");
		if (legacy)
		{
			head.append("body{margin:0;}");
		}
		if (offsetY != null && offsetY > 0)
		{
			head.append("html{transform:translateY(-").append(offsetY).append("px);transform-origin:0 0;}");
		}
		head.append("</style>");

		String html = content == null ? "" : content;
		if (html.toLowerCase(Locale.ROOT).contains("<html"))
		{
			Matcher headMatcher = HEAD_START.matcher(html);
			if (headMatcher.find())
			{
				return html.substring(0, headMatcher.end()) + head + html.substring(headMatcher.end());
			}
			Matcher htmlMatcher = HTML_START.matcher(html);
			if (htmlMatcher.find())
			{
				return html.substring(0, htmlMatcher.end()) + "<head>" + head + "</head>" + html.substring(htmlMatcher.end());
			}
		}
		return "<!DOCTYPE html><html><head>" + head + "</head><body>" + html + "</body></html>";
	}

	public static String escapeAttribute(String value)
	{
		return value.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
