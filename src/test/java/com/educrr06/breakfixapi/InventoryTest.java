package com.educrr06.breakfixapi;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.pattern.PathPattern;

import java.util.Set;

@SpringBootTest
public class InventoryTest {

    @Autowired 
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mapping;

    @Test
    void testOldEndpoints() throws Exception {
        mapping.getHandlerMethods().keySet().forEach((key) -> {
            if(key.getPathPatternsCondition() == null) {
                return;
            }
            Set<PathPattern> urls = key.getPathPatternsCondition().getPatterns();
            urls.forEach((url) -> {
                if (url.getPatternString().startsWith("/api/v1")) {
                    throw new RuntimeException("Old endpoint found: " + url.getPatternString());
                }
            });
        });
    }


}