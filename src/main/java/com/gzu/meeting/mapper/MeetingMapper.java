package com.gzu.meeting.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gzu.meeting.entity.Meeting;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface MeetingMapper extends BaseMapper<Meeting> {

    /** 动态 SQL：多条件组合查询 */
    List<Meeting> selectByOptions(@Param("roomId") Integer roomId,
                                  @Param("meetingType") String meetingType,
                                  @Param("status") String status,
                                  @Param("keyword") String keyword);

    /** foreach 集合查询 */
    List<Meeting> selectByStatusList(@Param("statusList") List<String> statusList);

    /** 会议室时间冲突检测，excludeId 用于编辑时排除自身 */
    int countConflict(@Param("roomId") Integer roomId,
                      @Param("startTime") LocalDateTime startTime,
                      @Param("endTime") LocalDateTime endTime,
                      @Param("excludeId") Integer excludeId);

    /** 查询某用户参与的会议编号，用于普通工作人员数据隔离 */
    List<Integer> selectIdsByUser(@Param("userId") Integer userId);

    /**
     * 锁定会议室行（SELECT ... FOR UPDATE），用于预约/改期时串行化同一会议室的冲突检测。
     * 必须在事务内调用，事务提交或回滚后行锁释放；会议室不存在时返回 null。
     */
    Integer lockRoomForUpdate(@Param("roomId") Integer roomId);
}
