package com.actor.work.agent;

import com.actor.work.agent.Agent;
import com.actor.work.agent.AgentDto;
import com.actor.work.agent.CreateAgentRequest;
import com.actor.work.agent.UpdateAgentRequest;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.work.agent.AgentRepository;
import com.actor.shared.mapper.DtoMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class AgentService {

    private final AgentRepository agentRepository;
    private final DtoMapper mapper;

    public AgentService(AgentRepository agentRepository, DtoMapper mapper) {
        this.agentRepository = agentRepository;
        this.mapper = mapper;
    }

    public List<AgentDto> getAll() {
        return agentRepository.findByIsActiveTrue().stream().map(mapper::toAgentDto).toList();
    }

    public AgentDto getById(UUID agentId) {
        return mapper.toAgentDto(agentRepository.findById(agentId)
                .orElseThrow(() -> new ResourceNotFoundException("Agent not found")));
    }

    @Transactional
    public AgentDto create(CreateAgentRequest req) {
        Agent agent = new Agent();
        agent.setName(req.name());
        agent.setRole(req.role());
        agent.setSystemPrompt(req.systemPrompt());
        agent.setDescription(req.description());
        agent.setModel(req.model());
        return mapper.toAgentDto(agentRepository.save(agent));
    }

    @Transactional
    public AgentDto update(UUID agentId, UpdateAgentRequest req) {
        Agent agent = agentRepository.findById(agentId)
                .orElseThrow(() -> new ResourceNotFoundException("Agent not found"));
        if (req.name() != null) agent.setName(req.name());
        if (req.systemPrompt() != null) agent.setSystemPrompt(req.systemPrompt());
        if (req.description() != null) agent.setDescription(req.description());
        if (req.model() != null) agent.setModel(req.model());
        if (req.isActive() != null) agent.setActive(req.isActive());
        return mapper.toAgentDto(agentRepository.save(agent));
    }

    public List<AgentDto> getAllForAdmin() {
        return agentRepository.findAll().stream().map(mapper::toAgentDto).toList();
    }

    @Transactional
    public AgentDto toggleActive(UUID agentId) {
        Agent agent = agentRepository.findById(agentId)
                .orElseThrow(() -> new ResourceNotFoundException("Agent not found"));
        agent.setActive(!agent.isActive());
        return mapper.toAgentDto(agentRepository.save(agent));
    }

    @Transactional
    public void deactivate(UUID agentId) {
        Agent agent = agentRepository.findById(agentId)
                .orElseThrow(() -> new ResourceNotFoundException("Agent not found"));
        agent.setActive(false);
        agentRepository.save(agent);
    }
}
