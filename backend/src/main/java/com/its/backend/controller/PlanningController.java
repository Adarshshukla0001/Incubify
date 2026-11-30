package com.its.backend.controller;

import com.its.backend.dto.PlanRequest;
import com.its.backend.dto.PlanResultDto;
import com.its.backend.dto.ResourcePlanDto;
import jakarta.validation.Valid;
import com.its.backend.service.ResourcePlanningService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/planning")
@RequiredArgsConstructor
public class PlanningController {

    private final ResourcePlanningService planningService;

    /** Public: /api/planning/estimate?people=12[&centerId=...] */
    @GetMapping("/estimate")
    public ResourcePlanDto estimate(@RequestParam int people, @RequestParam(required = false) UUID centerId) {
        return planningService.estimate(people, centerId);
    }

    /** Public: the full requirement planner. Body = PlanRequest (teams, peoplePerTeam, meetingRooms, needLab, ...). */
    @PostMapping("/plan")
    public PlanResultDto plan(@Valid @RequestBody PlanRequest request) {
        return planningService.estimateRequirement(request);
    }
}
