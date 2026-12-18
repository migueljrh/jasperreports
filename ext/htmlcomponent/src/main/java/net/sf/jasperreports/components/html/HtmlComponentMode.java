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

/**
 * Rendering mode of the {@link HtmlComponent}.
 */
public enum HtmlComponentMode
{
	/**
	 * Behaviour of the JasperReports 6 HTML component ({@code hc:html}): the HTML is
	 * rendered in a fixed box; no filtering by default.
	 * Set by the JRXML v6 to v7 converter on converted reports.
	 */
	LEGACY("legacy"),

	/**
	 * Behaviour compatible with the Jaspersoft Pro HTML component: the Pro options
	 * ({@code com.jaspersoft.jasperreports.html.component.*}) are applied.
	 * Default when no mode is set.
	 */
	PRO("pro");

	private final String name;

	HtmlComponentMode(String name)
	{
		this.name = name;
	}

	public String getName()
	{
		return name;
	}

	/**
	 * @return the mode with the given name (case insensitive), {@link #PRO} if the name is unknown or null
	 */
	public static HtmlComponentMode byName(String name)
	{
		if (name != null && LEGACY.name.equalsIgnoreCase(name.trim()))
		{
			return LEGACY;
		}
		return PRO;
	}
}
