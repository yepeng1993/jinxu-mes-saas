package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.RoleSaveDTO;
import com.jinxu.mes.entity.RoleDO;
import com.jinxu.mes.vo.RoleVO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 角色 DO / DTO / VO 转换器
 */
@Component
public class RoleAssembler {

    /** 角色 DO → VO */
    public RoleVO toRoleVO(RoleDO s) {
        if (s == null) {
            return null;
        }
        RoleVO vo = new RoleVO();
        vo.setId(s.getId());
        vo.setTenantId(s.getTenantId());
        vo.setCreatedAt(s.getCreatedAt());
        vo.setRoleCode(s.getRoleCode());
        vo.setRoleName(s.getRoleName());
        vo.setDescription(s.getDescription());
        return vo;
    }

    /** 角色 DO 列表 → VO 列表 */
    public List<RoleVO> toRoleVOList(List<RoleDO> sources) {
        List<RoleVO> list = new ArrayList<>(sources.size());
        for (RoleDO s : sources) {
            list.add(toRoleVO(s));
        }
        return list;
    }

    /** 角色 DTO → DO */
    public RoleDO toRoleDO(RoleSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        RoleDO d = new RoleDO();
        d.setId(dto.getId());
        d.setRoleCode(dto.getRoleCode());
        d.setRoleName(dto.getRoleName());
        d.setDescription(dto.getDescription());
        return d;
    }
}
