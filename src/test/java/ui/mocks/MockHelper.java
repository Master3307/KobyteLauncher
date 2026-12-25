/*
 * ATLauncher - https://github.com/ATLauncher/ATLauncher
 * Copyright (C) 2013-2022 ATLauncher
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package ui.mocks;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.mockserver.client.ForwardChainExpectation;
import org.mockserver.integration.ClientAndServer;
import org.mockserver.model.BinaryBody;
import org.mockserver.model.HttpRequest;
import org.mockserver.model.HttpResponse;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class MockHelper {
    public static void mockNoResponseSuccess(ClientAndServer mockServer, String method, String host, String path) {
        mockServer.when(HttpRequest.request().withMethod(method).withHeader("Host", host).withPath(path))
                .respond(HttpResponse.response().withStatusCode(200).withHeader("Content-Type", "application/json"));
    }

    public static void mockJson(ClientAndServer mockServer, String method, String host, String path,
            String responseFile) {
        mock(mockServer, method, host, path, responseFile, ResponseType.JSON);
    }

    public static void mockMojangLogin(ClientAndServer mockServer, String method, String host, String path,
            String responseFile) {
        mock(mockServer, method, host, path, responseFile, ResponseType.MOJANG_LOGIN);
    }

    public static void mockPng(ClientAndServer mockServer, String method, String host, String path,
            String responseFile) {
        mock(mockServer, method, host, path, responseFile, ResponseType.PNG);
    }

    public static void mockJar(ClientAndServer mockServer, String method, String host, String path,
            String responseFile) {
        mock(mockServer, method, host, path, responseFile, ResponseType.JAR);
    }

    public static void mockXml(ClientAndServer mockServer, String method, String host, String path,
            String responseFile) {
        mock(mockServer, method, host, path, responseFile, ResponseType.XML);
    }

    public static void mockTxt(ClientAndServer mockServer, String method, String host, String path,
            String responseFile) {
        mock(mockServer, method, host, path, responseFile, ResponseType.TXT);
    }

    public static void mock(ClientAndServer mockServer, String method, String host, String path, String responseFile,
            ResponseType responseType) {
        try {
            Path filePath = Paths
                    .get(String.format("src/test/resources/mocks/%s/%s", host.replace(".", "-"), responseFile));

            ForwardChainExpectation expectation = mockServer
                    .when(HttpRequest.request().withMethod(method).withHeader("Host", host).withPath(path));

            switch (responseType) {
                case MOJANG_LOGIN:
                    expectation.respond(request -> {
                        JsonObject requestBody = JsonParser.parseString(request.getBodyAsString()).getAsJsonObject();
                        String clientToken = requestBody.get("clientToken").getAsString();

                        return HttpResponse.response().withStatusCode(200)
                                .withHeader("Content-Type", "application/json")
                                .withBody(new String(Files.readAllBytes(filePath), StandardCharsets.UTF_8)
                                        .replace("{{CLIENT_TOKEN}}", clientToken));
                    });
                    break;
                case PNG:
                case XML:
                case JAR:
                case TXT:
                    expectation.respond(HttpResponse.response().withStatusCode(200)
                            .withHeader("Content-Type", getContentType(responseType))
                            .withHeader("Content-Disposition",
                                    "form-data; name=\"" + responseFile + "\"; filename=\"" + responseFile + "\"")
                            .withBody(BinaryBody.binary(Files.readAllBytes(filePath))));
                    break;
                case JSON:
                default:
                    expectation.respond(
                            HttpResponse.response().withStatusCode(200).withHeader("Content-Type", "application/json")
                                    .withBody(new String(Files.readAllBytes(filePath), StandardCharsets.UTF_8)));
                    break;
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static String getContentType(ResponseType responseType) {
        switch (responseType) {
            case JAR:
                return "application/java-archive";
            case XML:
                return "application/xml";
            case TXT:
                return "plain/text";
            case PNG:
                return "image/png";
            case JSON:
            default:
                return "application/json";
        }
    }
}
