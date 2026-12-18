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

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import net.sf.jasperreports.engine.JRExpressionCollector;
import net.sf.jasperreports.engine.base.JRBaseObjectFactory;
import net.sf.jasperreports.engine.component.Component;
import net.sf.jasperreports.engine.component.ComponentCompiler;
import net.sf.jasperreports.engine.design.JRVerifier;
import net.sf.jasperreports.engine.type.EvaluationTimeEnum;

/**
 * Compiler for the {@link HtmlComponent}.
 */
public class HtmlComponentCompiler implements ComponentCompiler
{
	private static final Log log = LogFactory.getLog(HtmlComponentCompiler.class);

	@Override
	public void collectExpressions(Component component, JRExpressionCollector collector)
	{
		HtmlComponent htmlComponent = (HtmlComponent) component;
		collector.addExpression(htmlComponent.getContentExpression());
	}

	@Override
	public Component toCompiledComponent(Component component, JRBaseObjectFactory baseFactory)
	{
		HtmlComponent htmlComponent = (HtmlComponent) component;
		return new HtmlComponent(htmlComponent, baseFactory);
	}

	@Override
	public void verify(Component component, JRVerifier verifier)
	{
		HtmlComponent htmlComponent = (HtmlComponent) component;

		// The content expression is optional, as in the JasperReports 6 HTML component
		// and in the Jaspersoft Pro HTML component (minOccurs="0"): without it an empty
		// box is printed, so this is only a warning and not a compilation error.
		if (htmlComponent.getContentExpression() == null)
		{
			log.warn("No content expression set for HTML component; an empty box will be printed.");
		}

		if (htmlComponent.getEvaluationTime() == EvaluationTimeEnum.GROUP)
		{
			String groupName = htmlComponent.getEvaluationGroup();
			if (groupName == null)
			{
				verifier.addBrokenRule("Evaluation group not set for HTML component", htmlComponent);
			}
			else if (!verifier.getReportDesign().getGroupsMap().containsKey(groupName))
			{
				verifier.addBrokenRule("HTML component evaluation group \"" + groupName + "\" not found", htmlComponent);
			}
		}
	}
}
