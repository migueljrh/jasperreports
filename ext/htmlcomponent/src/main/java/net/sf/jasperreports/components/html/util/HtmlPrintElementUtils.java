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

import net.sf.jasperreports.engine.DefaultJasperReportsContext;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRPropertiesUtil;
import net.sf.jasperreports.engine.JasperReportsContext;
import net.sf.jasperreports.engine.util.JRSingletonCache;

/**
 * Looks up the configured {@link HtmlPrintElementFactory}.
 * <p>
 * The factory class can be set with the property {@value #PROPERTY_HTML_PRINTELEMENT_FACTORY}
 * (same property as in JasperReports 6). By default {@link DefaultHtmlPrintElementFactory} is used.
 */
public final class HtmlPrintElementUtils
{
	public static final String PROPERTY_HTML_PRINTELEMENT_FACTORY =
		JRPropertiesUtil.PROPERTY_PREFIX + "html.printelement.factory";

	private static final JRSingletonCache<HtmlPrintElementFactory> cache =
		new JRSingletonCache<>(HtmlPrintElementFactory.class);

	public static HtmlPrintElementFactory getHtmlPrintElementFactory(JasperReportsContext jasperReportsContext) throws JRException
	{
		JasperReportsContext context = jasperReportsContext == null
				? DefaultJasperReportsContext.getInstance()
				: jasperReportsContext;
		String factoryClassName = JRPropertiesUtil.getInstance(context).getProperty(PROPERTY_HTML_PRINTELEMENT_FACTORY);
		if (factoryClassName == null)
		{
			factoryClassName = DefaultHtmlPrintElementFactory.class.getName();
		}
		return cache.getCachedInstance(factoryClassName);
	}

	public static HtmlPrintElement getHtmlPrintElement(JasperReportsContext jasperReportsContext) throws JRException
	{
		return getHtmlPrintElementFactory(jasperReportsContext).getHtmlPrintElement();
	}

	private HtmlPrintElementUtils()
	{
	}
}
