package com.ecommerce.search.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

@Getter
public class ProductChangeEvent extends ApplicationEvent {

    private final ChangeType changeType;
    private final Long productId;

    public ProductChangeEvent(Object source, ChangeType changeType, Long productId) {
        super(source);
        this.changeType = changeType;
        this.productId = productId;
    }

    public enum ChangeType {
        CREATE,
        UPDATE,
        DELETE
    }
}
