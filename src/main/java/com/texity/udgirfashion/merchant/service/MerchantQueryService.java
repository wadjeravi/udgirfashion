package com.texity.udgirfashion.merchant.service;

import com.texity.udgirfashion.common.exception.BusinessException;
import com.texity.udgirfashion.common.exception.ErrorCode;
import com.texity.udgirfashion.merchant.entity.Merchant;
import com.texity.udgirfashion.merchant.repository.MerchantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class MerchantQueryService {

    private final MerchantRepository merchants;

    public MerchantQueryService(MerchantRepository merchants) {
        this.merchants = merchants;
    }

    /** Merchant writes need an ACTIVE store (design doc §10). Reads are allowed in any status. */
    public void requireActive(long merchantId) {
        Merchant merchant = merchants.findById(merchantId).orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN));
        if (!"ACTIVE".equals(merchant.getStatus())) {
            throw new BusinessException(ErrorCode.MERCHANT_NOT_ACTIVE);
        }
    }
}
