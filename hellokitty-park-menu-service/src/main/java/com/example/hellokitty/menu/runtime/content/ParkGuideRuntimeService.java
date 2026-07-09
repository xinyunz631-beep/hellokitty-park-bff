package com.example.hellokitty.menu.runtime.content;

import com.example.hellokitty.common.content.ParkGuidePageView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;

/**
 * 园区导览运行态只读服务。
 */
@Service
public class ParkGuideRuntimeService {

    private final ParkGuideRuntimeRepository parkGuideRuntimeRepository;

    public ParkGuideRuntimeService(ParkGuideRuntimeRepository parkGuideRuntimeRepository) {
        this.parkGuideRuntimeRepository = parkGuideRuntimeRepository;
    }

    @RateLimited(resource = "content-runtime-park-guide")
    public ParkGuidePageView page() {
        return parkGuideRuntimeRepository.findPage();
    }
}
