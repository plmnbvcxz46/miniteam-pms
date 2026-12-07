package org.miniteam.pms.system.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.miniteam.pms.common.exception.BusinessException;
import org.miniteam.pms.common.result.ResultCode;
import org.miniteam.pms.system.dto.ConfigItemVO;
import org.miniteam.pms.system.entity.SysConfig;
import org.miniteam.pms.system.mapper.ConfigMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConfigService {

    private static final String WEIGHT_PREFIX = "priority.weight.";
    private static final double WEIGHT_SUM_MIN = 1e-9;
    /** 建议四个优先级权重之和为 1（允许 ±0.001 误差），与前端批量校验保持一致。 */
    static final double WEIGHT_SUM_TOLERANCE = 0.001;

    private final ConfigMapper mapper;

    public ConfigService(ConfigMapper mapper) {
        this.mapper = mapper;
    }

    public List<ConfigItemVO> list() {
        return mapper.listAll().stream().map(ConfigItemVO::of).toList();
    }

    @Transactional
    public ConfigItemVO update(String key, String value) {
        if (mapper.findByKey(key) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "参数不存在");
        }
        if (value == null || value.isBlank()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "参数值不能为空");
        }
        String normalized = value.trim();
        validate(key, normalized);
        mapper.updateValue(key, normalized);
        return ConfigItemVO.of(mapper.findByKey(key));
    }

    /**
     * 按参数类型校验取值。
     * 优先级权重是逐个保存的（单次请求不能强制中间态和为 1），因此这里强制每个权重在 [0, 1]
     * 且替换当前项后的四项权重之和大于 0（拒绝全 0 权重）；建议四项之和为 1（允许 ±0.001 误差）。
     */
    private void validate(String key, String value) {
        if (key.startsWith(WEIGHT_PREFIX)) {
            double v = parseNumber(value, "须为数字");
            if (v < 0 || v > 1) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "取值须在 0 到 1 之间");
            }
            validateWeightSum(key, v);
        } else if (key.equals("priority.alpha")) {
            if (parseNumber(value, "须为数字") < 0) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "不能小于 0");
            }
        } else if (key.equals("priority.top_n") || key.equals("member.weekly_capacity")) {
            int v = parseInt(value, "须为 1 到 1000 的整数");
            if (v < 1 || v > 1000) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "须为 1 到 1000 的整数");
            }
        }
    }

    private void validateWeightSum(String key, double newValue) {
        Map<String, Double> weights = new LinkedHashMap<>();
        for (SysConfig item : mapper.listAll()) {
            if (item.getConfigKey() != null && item.getConfigKey().startsWith(WEIGHT_PREFIX)) {
                try {
                    double v = Double.parseDouble(item.getConfigValue().trim());
                    if (Double.isFinite(v) && v >= 0) {
                        weights.put(item.getConfigKey(), v);
                    }
                } catch (NumberFormatException | NullPointerException ignored) {
                    // 忽略异常旧值，由后续保存修复
                }
            }
        }
        weights.put(key, newValue);
        double sum = weights.values().stream().mapToDouble(Double::doubleValue).sum();
        if (sum <= WEIGHT_SUM_MIN) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "四个优先级权重之和须大于 0");
        }
    }

    private static double parseNumber(String value, String message) {
        try {
            double v = Double.parseDouble(value);
            if (!Double.isFinite(v)) {
                throw new NumberFormatException();
            }
            return v;
        } catch (NumberFormatException e) {
            throw new BusinessException(ResultCode.BAD_REQUEST, message);
        }
    }

    private static int parseInt(String value, String message) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new BusinessException(ResultCode.BAD_REQUEST, message);
        }
    }
}
