package com.hackerrank.sample.application.service;

import com.hackerrank.sample.application.service.base.BaseApplicationService;
import com.hackerrank.sample.domain.command.GetProductRequestQuery;
import com.hackerrank.sample.domain.exception.ValidationException;
import com.hackerrank.sample.domain.exception.RequestNotFoundException;
import com.hackerrank.sample.domain.model.ProductRequest;
import com.hackerrank.sample.domain.port.in.GetProductRequestUseCase;
import com.hackerrank.sample.domain.port.out.ProductRequestRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class GetProductRequestService
        extends BaseApplicationService<GetProductRequestQuery, ProductRequest>
        implements GetProductRequestUseCase {

    private final ProductRequestRepository productRequestRepository;

    public GetProductRequestService(ProductRequestRepository productRequestRepository) {
        this.productRequestRepository = productRequestRepository;
    }

    @Override
    public ProductRequest execute(String requestId) {
        return super.execute(new GetProductRequestQuery(UUID.fromString(requestId)));
    }

    @Override
    protected void validate(GetProductRequestQuery command) {
        if (command == null) throw new ValidationException("command must not be null");
        if (command.requestId() == null) throw new ValidationException("requestId is required");
    }

    @Override
    protected ProductRequest process(GetProductRequestQuery command) {
        return productRequestRepository.findById(command.requestId())
                .orElseThrow(() -> new RequestNotFoundException(command.requestId().toString()));
    }
}
