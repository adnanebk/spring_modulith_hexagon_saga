package com.example.demo.stock.infra.adapters.mappers;

import com.example.demo.stock.domain.Product;
import com.example.demo.stock.domain.ProductChangeRequest;
import com.example.demo.stock.domain.page.ProductPage;
import com.example.demo.stock.infra.dto.ProductPatchRequest;
import com.example.demo.stock.infra.dto.ProductResponseDto;
import com.example.demo.stock.infra.dto.ProductSearchResponseDto;
import com.example.demo.stock.infra.entities.ProductEntity;
import org.springframework.beans.BeanUtils;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

@Component
public class ProductMapper {

    public Product toModel(ProductEntity productEntity){
        Product product = new Product();
        BeanUtils.copyProperties(productEntity, product);
        return product;
    }

    public ProductEntity toEntity(Product product){
        ProductEntity productEntity = new ProductEntity();
        BeanUtils.copyProperties(product, productEntity);
        return productEntity;
    }

    public ProductPage toModel(Page<ProductEntity> page) {
      return new ProductPage(page.getContent().stream().map(this::toModel).toList(), page.getNumber(), page.getSize(), (int)page.getTotalElements());
    }

    public ProductSearchResponseDto toResponse(ProductPage page) {
        return new ProductSearchResponseDto(
                page.data().stream().map(this::toResponse).toList(),
                page.page(),
                page.size(),
                page.totalElements()
        );
    }

    private ProductResponseDto toResponse(Product product) {
        return new ProductResponseDto(
                product.getId(),
                product.getName(),
                product.getCategory(),
                product.getDescription(),
                product.getPrice(),
                product.getAmountInStock()
        );
    }

    public ProductChangeRequest toProductChangeRequest(Integer id,ProductPatchRequest request) {
        ProductChangeRequest changeRequest = new ProductChangeRequest(id);
        if (request == null )
            return changeRequest;
        request.name().ifPresent(name->changeRequest.getName().setValue(name));
        request.price().ifPresent(price->changeRequest.getPrice().setValue(price));
        request.description().ifPresent(description->changeRequest.getDescription().setValue(description));
        request.amountInStock().ifPresent(amountInStock->changeRequest.getAmountInStock().setValue(amountInStock));
        return changeRequest;
    }
}
