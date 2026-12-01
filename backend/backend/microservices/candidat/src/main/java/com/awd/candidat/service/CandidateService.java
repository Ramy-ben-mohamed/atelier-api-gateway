package com.awd.candidat.service;

import com.awd.candidat.client.JobClient;
import com.awd.candidat.dto.CandidateRequest;
import com.awd.candidat.dto.CandidateResponse;
import com.awd.candidat.dto.JobDTO;
import com.awd.candidat.entity.Address;
import com.awd.candidat.entity.Candidate;
import com.awd.candidat.exception.ConflictException;
import com.awd.candidat.exception.ResourceNotFoundException;
import com.awd.candidat.mapper.CandidatMapper;
import com.awd.candidat.repository.CandidateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class CandidateService {

    private final CandidateRepository candidateRepository;
    private final AddressService addressService;
    /** Client Feign vers le micro-service Job. */
    private final JobClient jobServiceClient;

    public CandidateService(CandidateRepository candidateRepository, AddressService addressService,
                            JobClient jobServiceClient) {
        this.candidateRepository = candidateRepository;
        this.addressService = addressService;
        this.jobServiceClient = jobServiceClient;
    }

    @Transactional(readOnly = true)
    public List<CandidateResponse> findAll() {
        return candidateRepository.findAll().stream().map(CandidatMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public CandidateResponse findById(Long id) {
        return CandidatMapper.toResponse(getCandidate(id));
    }

    public CandidateResponse create(CandidateRequest request) {
        if (candidateRepository.existsByEmailIgnoreCase(request.email())) {
            throw new ConflictException("A candidate with email " + request.email() + " already exists");
        }
        Candidate saved = candidateRepository.save(CandidatMapper.toEntity(request));
        return CandidatMapper.toResponse(saved);
    }

    public CandidateResponse update(Long id, CandidateRequest request) {
        Candidate candidate = getCandidate(id);
        if (candidateRepository.existsByEmailIgnoreCaseAndIdNot(request.email(), id)) {
            throw new ConflictException("A candidate with email " + request.email() + " already exists");
        }
        candidate.setFirstname(request.firstname());
        candidate.setLastname(request.lastname());
        candidate.setEmail(request.email());

        if (request.address() != null) {
            if (candidate.getAddress() != null) {
                CandidatMapper.updateEntity(candidate.getAddress(), request.address());
            } else {
                candidate.setAddress(CandidatMapper.toEntity(request.address()));
            }
        }
        return CandidatMapper.toResponse(candidateRepository.saveAndFlush(candidate));
    }

    public void delete(Long id) {
        // cascade also deletes the candidate's address
        candidateRepository.delete(getCandidate(id));
    }

    /** Links an existing address to a candidate (replacing any current link). */
    public CandidateResponse assignAddress(Long candidateId, Long addressId) {
        Candidate candidate = getCandidate(candidateId);
        Address address = addressService.getAddress(addressId);

        if (address.getCandidate() != null && !address.getCandidate().getId().equals(candidateId)) {
            throw new ConflictException("Address " + addressId + " is already assigned to candidate "
                    + address.getCandidate().getId());
        }
        candidate.setAddress(address);
        return CandidatMapper.toResponse(candidateRepository.saveAndFlush(candidate));
    }

    /** Unlinks the candidate's address. The address itself is kept. */
    public CandidateResponse removeAddress(Long candidateId) {
        Candidate candidate = getCandidate(candidateId);
        candidate.setAddress(null);
        return CandidatMapper.toResponse(candidateRepository.saveAndFlush(candidate));
    }

    // ---------- Atelier OpenFeign ----------

    /** Scénario 1 : liste des jobs, lue dans le micro-service Job. */
    @Transactional(readOnly = true)
    public List<JobDTO> getJobs() {
        return jobServiceClient.findAll();
    }

    /** Scénario 1 : un job par id. Un 404 du service Job lève FeignException.NotFound (-> 404). */
    @Transactional(readOnly = true)
    public JobDTO getJobById(Long id) {
        return jobServiceClient.findById(id);
    }

    /** Scénario 2 : jobs favoris du candidat, détaillés par appel au service Job. */
    @Transactional(readOnly = true)
    public List<JobDTO> getFavoriteJobs(Long candidateId) {
        List<Long> jobIds = getCandidate(candidateId).getFavoriteJobs().stream().sorted().toList();
        return jobIds.stream().map(jobServiceClient::findById).toList();
    }

    /** Scénario 2 : ajoute un job aux favoris, après avoir vérifié qu'il existe dans le service Job. */
    public void saveFavoriteJob(Long candidateId, Long jobId) {
        Candidate candidate = getCandidate(candidateId);
        jobServiceClient.findById(jobId); // FeignException.NotFound si le job n'existe pas
        candidate.getFavoriteJobs().add(jobId);
        candidateRepository.save(candidate);
    }

    private Candidate getCandidate(Long id) {
        return candidateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate", id));
    }
}
