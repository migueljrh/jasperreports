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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.sf.jasperreports.components.html.HtmlComponentProperties;
import net.sf.jasperreports.engine.JRPropertiesUtil;
import net.sf.jasperreports.engine.JasperReportsContext;

/**
 * Security checks and loading of URLs used by the HTML component on the server
 * (URL content, images referenced by the HTML).
 * <p>
 * Only the schemes listed in {@link HtmlComponentProperties#PROPERTY_ALLOWED_URL_SCHEMES}
 * (default {@value HtmlComponentProperties#DEFAULT_ALLOWED_URL_SCHEMES}) are allowed,
 * with connect/read timeouts and a maximum size, to limit server side request forgery
 * and local file access.
 */
public final class HtmlUrlLoader
{
	private static final Pattern CHARSET_PATTERN = Pattern.compile("charset=([^;\\s]+)", Pattern.CASE_INSENSITIVE);

	private HtmlUrlLoader()
	{
	}

	/**
	 * @return whether the URL uses one of the allowed schemes (comma separated list, case insensitive)
	 */
	public static boolean isAllowed(URL url, String allowedSchemes)
	{
		if (url == null || url.getProtocol() == null)
		{
			return false;
		}
		String schemes = allowedSchemes == null ? HtmlComponentProperties.DEFAULT_ALLOWED_URL_SCHEMES : allowedSchemes;
		String protocol = url.getProtocol().toLowerCase(Locale.ROOT);
		for (String scheme : schemes.split(","))
		{
			if (protocol.equals(scheme.trim().toLowerCase(Locale.ROOT)))
			{
				return true;
			}
		}
		return false;
	}

	/**
	 * Loads the content of an allowed URL as text.
	 *
	 * @return the content, or null if the URL is not allowed or cannot be loaded
	 */
	public static String loadText(JasperReportsContext jasperReportsContext, URL url, String allowedSchemes)
	{
		if (!isAllowed(url, allowedSchemes))
		{
			return null;
		}

		JRPropertiesUtil propertiesUtil = JRPropertiesUtil.getInstance(jasperReportsContext);
		int connectTimeout = propertiesUtil.getIntegerProperty(HtmlComponentProperties.PROPERTY_URL_CONNECT_TIMEOUT,
				HtmlComponentProperties.DEFAULT_CONNECT_TIMEOUT);
		int readTimeout = propertiesUtil.getIntegerProperty(HtmlComponentProperties.PROPERTY_URL_READ_TIMEOUT,
				HtmlComponentProperties.DEFAULT_READ_TIMEOUT);
		int maxSize = propertiesUtil.getIntegerProperty(HtmlComponentProperties.PROPERTY_URL_MAX_SIZE,
				HtmlComponentProperties.DEFAULT_URL_MAX_SIZE);

		try
		{
			URLConnection connection = url.openConnection();
			connection.setConnectTimeout(connectTimeout);
			connection.setReadTimeout(readTimeout);
			if (connection instanceof HttpURLConnection)
			{
				// redirects could lead to a not allowed scheme or host; they are not followed
				((HttpURLConnection) connection).setInstanceFollowRedirects(false);
			}

			Charset charset = StandardCharsets.UTF_8;
			String contentType = connection.getContentType();
			if (contentType != null)
			{
				Matcher matcher = CHARSET_PATTERN.matcher(contentType);
				if (matcher.find())
				{
					try
					{
						charset = Charset.forName(matcher.group(1).replace("\"", ""));
					}
					catch (Exception e)
					{
						// keep UTF-8
					}
				}
			}

			try (InputStream in = connection.getInputStream())
			{
				ByteArrayOutputStream out = new ByteArrayOutputStream();
				byte[] buffer = new byte[8192];
				int read;
				int total = 0;
				while ((read = in.read(buffer)) != -1)
				{
					total += read;
					if (total > maxSize)
					{
						return null;
					}
					out.write(buffer, 0, read);
				}
				return new String(out.toByteArray(), charset);
			}
		}
		catch (IOException e)
		{
			return null;
		}
	}
}
