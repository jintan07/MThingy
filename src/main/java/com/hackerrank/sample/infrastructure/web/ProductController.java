package com.hackerrank.sample.infrastructure.web;

import com.hackerrank.sample.domain.command.CreateProductCommand;
import com.hackerrank.sample.domain.command.FindAllProductsCommand;
import com.hackerrank.sample.domain.command.PauseProductCommand;
import com.hackerrank.sample.domain.command.UpdateProductCommand;
import com.hackerrank.sample.domain.exception.PageSizeExceededException;
import com.hackerrank.sample.domain.exception.ValidationException;
import com.hackerrank.sample.domain.model.Product;
import com.hackerrank.sample.domain.port.in.CreateProductUseCase;
import com.hackerrank.sample.domain.port.in.GetProductBySkuUseCase;
import com.hackerrank.sample.domain.port.in.GetProductStockUseCase;
import com.hackerrank.sample.domain.port.in.PauseProductUseCase;
import com.hackerrank.sample.domain.port.in.UpdateProductUseCase;
import com.hackerrank.sample.shared.ApiResponse;
import com.hackerrank.sample.shared.dto.CreateProductRequest;
import com.hackerrank.sample.shared.dto.PageResult;
import com.hackerrank.sample.shared.dto.ProductRequestResponse;
import com.hackerrank.sample.shared.dto.ProductResponse;
import com.hackerrank.sample.shared.dto.UpdateProductRequest;
import com.hackerrank.sample.shared.mapper.ProductMapper;
import com.hackerrank.sample.shared.mapper.ProductRequestMapper;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private static final int MAX_PAGE_SIZE = 100;

    private final GetProductStockUseCase getProductStockUseCase;
    private final CreateProductUseCase createProductUseCase;
    private final UpdateProductUseCase updateProductUseCase;
    private final PauseProductUseCase pauseProductUseCase;
    private final GetProductBySkuUseCase getProductBySkuUseCase;
    private final ProductMapper productMapper;
    private final ProductRequestMapper productRequestMapper;

    public ProductController(
            GetProductStockUseCase getProductStockUseCase,
            CreateProductUseCase createProductUseCase,
            UpdateProductUseCase updateProductUseCase,
            PauseProductUseCase pauseProductUseCase,
            GetProductBySkuUseCase getProductBySkuUseCase,
            ProductMapper productMapper,
            ProductRequestMapper productRequestMapper) {
        this.getProductStockUseCase = getProductStockUseCase;
        this.createProductUseCase = createProductUseCase;
        this.updateProductUseCase = updateProductUseCase;
        this.pauseProductUseCase = pauseProductUseCase;
        this.getProductBySkuUseCase = getProductBySkuUseCase;
        this.productMapper = productMapper;
        this.productRequestMapper = productRequestMapper;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResult<ProductResponse>>> findAll(
            @RequestParam(required = false) String filter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "id,asc") String sort) {

        if (page < 0) {
            throw new ValidationException("page must be >= 0");
        }

        if (size > MAX_PAGE_SIZE) {
            throw new PageSizeExceededException();
        }

        Sort sortOrder = parseSort(sort);
        var command = new FindAllProductsCommand(filter, PageRequest.of(page, size, sortOrder));
        Page<Product> result = getProductStockUseCase.execute(command);
        Page<ProductResponse> responsePage = result.map(productMapper::toResponse);
        PageResult<ProductResponse> pageResult = PageResult.from(responsePage);
        return ResponseEntity.ok(ApiResponse.ok(pageResult));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ProductRequestResponse>> create(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateProductRequest body) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            idempotencyKey = UUID.randomUUID().toString();
        }

        var command = new CreateProductCommand(
            idempotencyKey,
            body.sku(),
            body.name(),
            body.description(),
            body.price(),
            body.stock(),
            body.userId()
        );
        var result = createProductUseCase.execute(command);
        return ResponseEntity.accepted().body(ApiResponse.ok(productRequestMapper.toResponse(result)));
    }

    @PutMapping("/{sku}")
    public ResponseEntity<ApiResponse<ProductRequestResponse>> update(
            @PathVariable String sku,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody UpdateProductRequest body) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            idempotencyKey = UUID.randomUUID().toString();
        }

        var command = new UpdateProductCommand(
            idempotencyKey,
            sku,
            body.name(),
            body.description(),
            body.price(),
            body.stock()
        );
        var result = updateProductUseCase.execute(command);
        return ResponseEntity.accepted().body(ApiResponse.ok(productRequestMapper.toResponse(result)));
    }

    @PatchMapping("/{sku}/pause")
    public ResponseEntity<ApiResponse<ProductRequestResponse>> pause(@PathVariable String sku) {
        var result = pauseProductUseCase.execute(new PauseProductCommand(sku));
        return ResponseEntity.accepted().body(ApiResponse.ok(productRequestMapper.toResponse(result)));
    }

    @GetMapping("/{sku}")
    public ResponseEntity<ApiResponse<ProductResponse>> getBySku(@PathVariable String sku) {
        Product product = getProductBySkuUseCase.execute(sku);
        return ResponseEntity.ok(ApiResponse.ok(productMapper.toResponse(product)));
    }

    private Sort parseSort(String sort) {
        String[] parts = sort.split(",");
        if (parts.length == 2) {
            Sort.Direction direction = Sort.Direction.fromOptionalString(parts[1].trim())
                .orElse(Sort.Direction.ASC);
            return Sort.by(direction, parts[0].trim());
        }
        return Sort.by(Sort.Direction.ASC, parts[0].trim());
    }
}
