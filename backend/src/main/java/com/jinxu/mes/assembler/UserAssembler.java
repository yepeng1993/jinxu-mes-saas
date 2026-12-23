package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.UserSaveDTO;
import com.jinxu.mes.entity.UserDO;
import com.jinxu.mes.vo.UserVO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户 DO / DTO / VO 转换器
 */
@Component
public class UserAssembler {

    /** 用户 DO → VO（不返回密码） */
    public UserVO toUserVO(UserDO s) {
        if (s == null) {
            return null;
        }
        UserVO vo = new UserVO();
        vo.setId(s.getId());
        vo.setTenantId(s.getTenantId());
        vo.setCreatedAt(s.getCreatedAt());
        vo.setUpdatedAt(s.getUpdatedAt());
        vo.setIsDeleted(s.getIsDeleted());
        vo.setUsername(s.getUsername());
        vo.setRealName(s.getRealName());
        vo.setPhone(s.getPhone());
        vo.setEmail(s.getEmail());
        vo.setRoleType(s.getRoleType());
        vo.setStatus(s.getStatus());
        return vo;
    }

    /** 用户 DO 列表 → VO 列表 */
    public List<UserVO> toUserVOList(List<UserDO> sources) {
        List<UserVO> list = new ArrayList<>(sources.size());
        for (UserDO s : sources) {
            list.add(toUserVO(s));
        }
        return list;
    }

    /** 用户 DTO → DO（密码由 Service 单独处理） */
    public UserDO toUserDO(UserSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        UserDO d = new UserDO();
        d.setId(dto.getId());
        d.setUsername(dto.getUsername());
        d.setRealName(dto.getRealName());
        d.setPhone(dto.getPhone());
        d.setEmail(dto.getEmail());
        d.setRoleType(dto.getRoleType());
        d.setStatus(dto.getStatus());
        return d;
    }
}
