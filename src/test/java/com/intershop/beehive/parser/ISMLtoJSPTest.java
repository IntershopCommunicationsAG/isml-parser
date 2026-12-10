/*
 * Copyright 2021 Intershop Communications AG.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.intershop.beehive.parser;

import com.intershop.beehive.isml.internal.parser.ISMLtoJSPcompiler;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.OutputStreamWriter;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * See {@link com.intershop.beehive.parser.ISMLtoJSP}.
 * 
 * @author stefanh
 */
class ISMLtoJSPTest
{
    @Test
    void testCompile() throws Exception
    {
        assertTrue(compile("#URLEx('', '',  Action('Default-Start'))#").contains("url("));
        assertTrue(compile(
                        "\"#sessionlessURLEx('','','',Action('Default-Start', '', application:Site:URL, application:Pipeline, application:DefaultCurrency, application:UrlIdentifie))#")
                                        .contains("url("));

        assertTrue(compile("#test(a + b)#").contains("customFunction(\"test\","));
        assertTrue(compile("#test()#").contains("customFunction(\"test\")"));
        assertTrue(compile("#test(a,b,c,isDefined(d))#").contains("customFunction(\"test\","));
        assertTrue(compile("#pipeline:pipeline#").contains("pipeline:pipeline"));
        assertTrue(compile("#pipeline:url#").contains("pipeline:url"));
        assertTrue(compile("#URL(Service(\"a/b\"))#").contains("URLServiceAction("));
        assertTrue(compile(
                        "\"#URLEX('','',Action('Default-Start', '', application:Site:URL, application:Pipeline, application:DefaultCurrency, application:UrlIdentifie))#")
                                        .contains("url("));
        assertTrue(compile("#localizeTextEx('A','',A:service)#").contains("localizeTextEx("));

        assertTrue(compile("#stringToHtml(webroot())#").contains("stringToHtml("));
    }

    /**
     * Tests the {@code padding} attribute of {@code ISPRINT}: a constant value is converted to an {@code int} at
     * compile time (decimal places are cut off), an expression is converted at runtime.
     */
    @Test
    void testCompilePrintPadding() throws Exception
    {
        assertTrue(compile("<isprint value=\"#a#\" padding=\"5\">").contains("value=pad(value,5);"));
        assertTrue(compile("<isprint value=\"#a#\" padding=\"5.7\">").contains("value=pad(value,5);"));
        assertTrue(compile("<isprint value=\"#a#\" padding=\"-3\">").contains("value=pad(value,-3);"));
        assertTrue(compile("<isprint value=\"#a#\" padding=\"#b#\">")
                        .contains("value=pad(value,((Number)("));
    }

    /**
     * The generated code must not call deprecated or removed APIs.
     */
    @Test
    void testCompileIscacheUsesGetHeader() throws Exception
    {
        String jsp = compile("<iscache type=\"relative\" hour=\"1\">");
        assertTrue(jsp.contains(".getHeader(TemplateConstants.PAGECACHE_HEADER)"));
        assertTrue(jsp.contains(".getHeader(TemplateConstants.EXT_PAGECACHE_HEADER)"));
        assertFalse(jsp.contains("getHeaderValue"));

        jsp = compile("<iscache type=\"daily\" hour=\"1\" minute=\"30\">");
        assertTrue(jsp.contains(".getHeader(TemplateConstants.EXT_PAGECACHE_HEADER)"));
        assertFalse(jsp.contains("getHeaderValue"));
    }

    @Test
    void testCompileIsfilebundleUsesGetCachedResources() throws Exception
    {
        String jsp = compile("<isfilebundle name=\"bundle\" processors=\"p\"><isrender><link rel=\"stylesheet\" href=\"x\"></isrender><isfile name=\"/a.css\"/></isfilebundle>");
        assertTrue(jsp.contains("filebundle.getCachedResources()"));
        assertFalse(jsp.contains("getChachedResources"));
    }

    @Test
    void testCompileIssetSessionScopeUsesNamingMgrGet() throws Exception
    {
        String jsp = compile("<isset name=\"a\" value=\"1\" scope=\"session\">");
        assertTrue(jsp.contains("NamingMgr.get(SessionMgr.class).getCurrentSession().putObject(\"T_a\", temp_obj)"));
        assertFalse(jsp.contains("lookupManager"));
        assertFalse(jsp.contains("REGISTRY_NAME"));
    }

    /**
     * {@code comment} and {@code version} are still accepted, but no longer result in code, because
     * {@code Cookie.setComment} and {@code Cookie.setVersion} do nothing since Servlet 6.0.
     */
    @Test
    void testCompileIscookieIgnoresCommentAndVersion() throws Exception
    {
        String jsp = compile(
                        "<iscookie name=\"n\" value=\"v\" comment=\"c\" version=\"1\" maxage=\"10\" path=\"/\">");
        assertTrue(jsp.contains("new Cookie("));
        assertTrue(jsp.contains("cookie.setMaxAge("));
        assertFalse(jsp.contains("setComment"));
        assertFalse(jsp.contains("setVersion"));

        jsp = compile("<iscookie name=\"n\" value=\"v\" comment=\"#c#\" version=\"#v#\">");
        assertFalse(jsp.contains("setComment"));
        assertFalse(jsp.contains("setVersion"));
    }

    @Test
    void testCompileDefaultImportsDoNotContainUUIDMgr() throws Exception
    {
        String jsp = compile("text");
        assertFalse(jsp.contains("UUIDMgr"));
        assertTrue(jsp.contains("com.intershop.beehive.core.capi.util.XMLHelper"));
    }

    @Test
    void testCompileEmbeddedElUsesJakartaEl() throws Exception
    {
        String jsp = compile("<isif condition=\"#${a.b} == 'x'#\">y</isif>");
        assertTrue(jsp.contains("getExpressionFactory().createValueExpression(pageContext.getELContext(), \"${a.b}\""));
        assertTrue(jsp.contains(".getValue(pageContext.getELContext())"));
        assertFalse(jsp.contains("getExpressionEvaluator"));
        assertFalse(jsp.contains("getVariableResolver"));
    }

    protected String compile(String source) throws Exception
    {
        ByteArrayInputStream in = new ByteArrayInputStream(source.getBytes());

        ISMLtoJSPcompiler compiler = new ISMLtoJSPcompiler(in);

        ByteArrayOutputStream jspOut = new ByteArrayOutputStream();

        compiler.compileTemplate(ISMLtoJSPcompiler.ALLOW_ALL, new OutputStreamWriter(jspOut), new File("test"), in);

        return new String(jspOut.toByteArray());
    }
}
