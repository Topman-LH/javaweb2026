package com.gzu.meeting.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/** 运营统计：聚合查询，返回 Map 列表；视图查询的强类型 VO 在 ViewQueryMapper 中。 */
@Mapper
public interface StatMapper {

    /** 会议类型分布 */
    @Select("SELECT meetingType, COUNT(*) AS cnt FROM meeting GROUP BY meetingType ORDER BY cnt DESC")
    List<Map<String, Object>> meetingTypeDistribution();

    /** 参会确认率 */
    @Select("SELECT attendStatus, COUNT(*) AS cnt FROM meeting_participant GROUP BY attendStatus")
    List<Map<String, Object>> attendStatusDistribution();

    /** 月度会议数量 */
    @Select("SELECT DATE_FORMAT(startTime, '%Y-%m') AS mon, COUNT(*) AS cnt FROM meeting GROUP BY mon ORDER BY mon")
    List<Map<String, Object>> monthlyMeetingCount();

    /** 平均评分 */
    @Select("SELECT ROUND(AVG(rating), 2) AS avgRating, COUNT(*) AS cnt FROM meeting_feedback")
    Map<String, Object> feedbackSummary();
}
