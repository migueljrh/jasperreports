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
package com.jaspersoft.jasperreports.htmlcomponent;

import org.owasp.html.PolicyFactory;

/**
 * Compatibility interface for HTML policy factory providers written for the Jaspersoft HTML Pro
 * component (property {@code com.jaspersoft.jasperreports.html.component.policy.factory.provider}).
 * <p>
 * Provider classes compiled against the HTML Pro component implement an interface with this name.
 * Without it, such classes could not be loaded. This interface has the same name and the same single
 * method, so that these classes can be used without being changed or recompiled.
 * <p>
 * New providers can implement {@link net.sf.jasperreports.components.html.HtmlPolicyFactoryProvider}
 * instead.
 */
public interface PolicyFactoryProvider
{
	/**
	 * Returns the OWASP policy used to sanitize the HTML content.
	 */
	PolicyFactory getPolicyFactory();
}
