package com.example.hellokitty.promotion.config;

import org.kie.api.KieServices;
import org.kie.api.builder.KieBuilder;
import org.kie.api.builder.KieFileSystem;
import org.kie.api.builder.Message;
import org.kie.api.runtime.KieContainer;

/**
 * 从 classpath 规则文件构建 Drools 容器。
 */
public final class PromotionKieContainerFactory {

    private PromotionKieContainerFactory() {
    }

    public static KieContainer create(KieServices kieServices) {
        KieFileSystem kieFileSystem = kieServices.newKieFileSystem();
        kieFileSystem.write(
                "src/main/resources/META-INF/kmodule.xml",
                kieServices.getResources().newClassPathResource("META-INF/kmodule.xml")
        );
        kieFileSystem.write(
                "src/main/resources/rules/promotion-rules.drl",
                kieServices.getResources().newClassPathResource("rules/promotion-rules.drl")
        );
        KieBuilder kieBuilder = kieServices.newKieBuilder(kieFileSystem).buildAll();
        if (kieBuilder.getResults().hasMessages(Message.Level.ERROR)) {
            throw new IllegalStateException(kieBuilder.getResults().toString());
        }
        return kieServices.newKieContainer(kieServices.getRepository().getDefaultReleaseId());
    }
}
