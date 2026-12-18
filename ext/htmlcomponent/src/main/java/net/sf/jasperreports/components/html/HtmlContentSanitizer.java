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

import java.lang.reflect.Method;
import java.util.regex.Pattern;

import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;

import net.sf.jasperreports.engine.JRRuntimeException;
import net.sf.jasperreports.engine.util.JRClassLoader;

/**
 * Filters the HTML content of the {@link HtmlComponent}, with the same options as the
 * Jaspersoft Pro HTML component:
 * <ul>
 * <li>{@code <script>} blocks are removed unless JavaScript is allowed;</li>
 * <li>if a list of allowed elements is set, only these elements are kept (OWASP Java HTML Sanitizer);</li>
 * <li>if a policy factory provider class is set, its OWASP policy is applied.</li>
 * </ul>
 */
public final class HtmlContentSanitizer
{
	private static final Pattern SCRIPT_PATTERN =
		Pattern.compile("<script\\b.*?</script\\s*>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

	private HtmlContentSanitizer()
	{
	}

	/**
	 * @param html the HTML content, may be null
	 * @param removeScripts whether {@code <script>} blocks are removed
	 * @param allowedElements comma separated list of allowed elements, or null
	 * @param policyFactoryProviderClass class name of the policy factory provider, or null
	 * @return the filtered HTML (null if the input is null)
	 */
	public static String sanitize(String html, boolean removeScripts, String allowedElements, String policyFactoryProviderClass)
	{
		if (html == null)
		{
			return null;
		}

		String result = html;

		if (removeScripts)
		{
			result = SCRIPT_PATTERN.matcher(result).replaceAll("");
		}

		if (allowedElements != null && !allowedElements.trim().isEmpty())
		{
			String[] elements = allowedElements.split(",");
			for (int i = 0; i < elements.length; i++)
			{
				elements[i] = elements[i].trim().toLowerCase();
			}
			result = new HtmlPolicyBuilder().allowElements(elements).toFactory().sanitize(result);
		}

		if (policyFactoryProviderClass != null && !policyFactoryProviderClass.trim().isEmpty())
		{
			result = getPolicyFactory(policyFactoryProviderClass.trim()).sanitize(result);
		}

		return result;
	}

	/**
	 * Instantiates the provider class and returns its policy factory.
	 * Supports {@link HtmlPolicyFactoryProvider} implementations, providers written for the
	 * Jaspersoft HTML Pro component ({@link com.jaspersoft.jasperreports.htmlcomponent.PolicyFactoryProvider})
	 * and any class with a public {@code getPolicyFactory()} method returning a {@link PolicyFactory}.
	 */
	public static PolicyFactory getPolicyFactory(String providerClassName)
	{
		try
		{
			Class<?> providerClass = JRClassLoader.loadClassForName(providerClassName);
			Object provider = providerClass.getDeclaredConstructor().newInstance();
			if (provider instanceof HtmlPolicyFactoryProvider)
			{
				return ((HtmlPolicyFactoryProvider) provider).getPolicyFactory();
			}
			if (provider instanceof com.jaspersoft.jasperreports.htmlcomponent.PolicyFactoryProvider)
			{
				return ((com.jaspersoft.jasperreports.htmlcomponent.PolicyFactoryProvider) provider).getPolicyFactory();
			}
			Method method = providerClass.getMethod("getPolicyFactory");
			Object policyFactory = method.invoke(provider);
			if (!(policyFactory instanceof PolicyFactory))
			{
				throw new JRRuntimeException("The method getPolicyFactory() of " + providerClassName
						+ " does not return an org.owasp.html.PolicyFactory");
			}
			return (PolicyFactory) policyFactory;
		}
		catch (JRRuntimeException e)
		{
			throw e;
		}
		catch (ClassNotFoundException e)
		{
			throw new JRRuntimeException("The HTML policy factory provider class " + providerClassName
					+ " was not found. Check that the JAR containing it is deployed (for example in WEB-INF/lib)"
					+ " and that the class name in the property " + HtmlComponentProperties.PROPERTY_POLICY_FACTORY_PROVIDER
					+ " is correct.", e);
		}
		catch (LinkageError e)
		{
			// the class was found but a class it depends on is missing (NoClassDefFoundError) or incompatible
			throw new JRRuntimeException("The HTML policy factory provider class " + providerClassName
					+ " could not be loaded because a class it depends on is missing or incompatible: "
					+ e.getMessage() + ". Check that all the JARs it needs (for example the OWASP Java HTML Sanitizer)"
					+ " are deployed.", e);
		}
		catch (NoSuchMethodException e)
		{
			throw new JRRuntimeException("The HTML policy factory provider class " + providerClassName
					+ " must have a public no-argument constructor and a public method getPolicyFactory()"
					+ " returning an org.owasp.html.PolicyFactory.", e);
		}
		catch (Exception e)
		{
			throw new JRRuntimeException("An error occurred while using/loading the HTML policy factory provider class "
					+ providerClassName, e);
		}
	}
}
