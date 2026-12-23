package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 系统公告发布入参。
 *
 * <p>仅管理员可调用；{@code receiverRole} 为空表示发给租户内全部启用用户。</p>
 */
@Data
public class NotifyPublishDTO {

    /** 公告标题 */
    @NotBlank(message = ErrorMsg.NOTIFY_TITLE_REQUIRED)
    @Size(max = 128, message = ErrorMsg.NOTIFY_TITLE_TOO_LONG)
    private String title;

    /** 公告正文 */
    @NotBlank(message = ErrorMsg.NOTIFY_CONTENT_REQUIRED)
    @Size(max = 512, message = ErrorMsg.NOTIFY_CONTENT_TOO_LONG)
    private String content;

    /** 级别：P0/P1/P2，为空默认 P2 */
    @Pattern(regexp = "^(P0|P1|P2)?$", message = ErrorMsg.NOTIFY_LEVEL_INVALID)
    private String level;

    /** 收件角色编码（如 ENGINEER），为空=全员 */
    private String receiverRole;
}
