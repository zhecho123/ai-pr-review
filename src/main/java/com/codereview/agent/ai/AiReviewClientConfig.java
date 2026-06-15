package com.codereview.agent.ai;

import com.codereview.agent.config.AgentProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

@Configuration
public class AiReviewClientConfig {

    @Bean
    public AiReviewClient aiReviewClient(AgentProperties properties) {
        AgentProperties.Model model = properties.getModel();
        if (StringUtils.hasText(model.getApiKey()) && !"mock".equalsIgnoreCase(model.getProvider())) {
            return new OpenAiCompatibleReviewClient(new RestTemplate(), model);
        }
        return new RuleBasedReviewClient();
    }
}
