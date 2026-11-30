/*
 * Copyright 2026 Intershop Communications AG.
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

import com.intershop.beehive.isml.capi.ISMLException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the error handling of {@link ISML2JSP#execute()}.
 */
class ISML2JSPTest
{
    /**
     * A custom tag with an attribute must not be self-closing; the ISML lexer rejects the {@code /}.
     */
    private static final String BROKEN_TEMPLATE = "<ISSticky selector=\"body\"/>";

    private static final String VALID_TEMPLATE = "<isif condition=\"#isDefined(a)#\">a</isif>";

    @TempDir
    Path tempDir;

    private Path srcDir;
    private Path destDir;

    @BeforeEach
    void createDirectories() throws IOException
    {
        srcDir = Files.createDirectories(tempDir.resolve("src"));
        destDir = tempDir.resolve("dest");
    }

    @Test
    void executeSucceedsForValidTemplates() throws Exception
    {
        writeTemplate("Valid.isml", VALID_TEMPLATE);

        createCompiler().execute();

        assertTrue(Files.isRegularFile(jspFile("Valid")));
    }

    @Test
    void executeFailsAndListsAllBrokenTemplatesByDefault() throws Exception
    {
        File broken1 = writeTemplate("Broken1.isml", BROKEN_TEMPLATE);
        File broken2 = writeTemplate("sub/Broken2.isml", BROKEN_TEMPLATE);
        writeTemplate("Valid.isml", VALID_TEMPLATE);

        ISML2JSP compiler = createCompiler();
        assertTrue(compiler.isFailOnError());

        ISMLException exception = assertThrows(ISMLException.class, compiler::execute);

        assertTrue(exception.getMessage().contains("2 of 3 ISML templates could not be compiled"),
                        exception.getMessage());
        assertTrue(exception.getMessage().contains(broken1.getAbsolutePath()), exception.getMessage());
        assertTrue(exception.getMessage().contains(broken2.getAbsolutePath()), exception.getMessage());
        assertTrue(Files.isRegularFile(jspFile("Valid")), "valid templates are compiled despite errors");
    }

    @Test
    void executeOnlyLogsBrokenTemplatesWithoutFailOnError() throws Exception
    {
        writeTemplate("Broken.isml", BROKEN_TEMPLATE);
        writeTemplate("Valid.isml", VALID_TEMPLATE);

        ISML2JSP compiler = createCompiler();
        compiler.setFailOnError(false);

        assertDoesNotThrow(compiler::execute);

        assertTrue(Files.isRegularFile(jspFile("Valid")));
        assertFalse(Files.exists(jspFile("Broken")));
    }

    private ISML2JSP createCompiler()
    {
        return new ISML2JSP(srcDir.toFile(), destDir.toFile(), StandardCharsets.UTF_8.name());
    }

    private File writeTemplate(String name, String content) throws IOException
    {
        Path template = srcDir.resolve("default").resolve(name);
        Files.createDirectories(template.getParent());
        Files.writeString(template, content, StandardCharsets.UTF_8);
        return template.toFile();
    }

    private Path jspFile(String templateName)
    {
        return destDir.resolve("default").resolve(templateName + ".jsp");
    }
}
