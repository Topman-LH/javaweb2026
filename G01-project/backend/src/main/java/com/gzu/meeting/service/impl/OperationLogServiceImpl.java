package com.gzu.meeting.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.gzu.meeting.entity.OperationLog;
import com.gzu.meeting.mapper.OperationLogMapper;
import com.gzu.meeting.service.OperationLogService;
import org.springframework.stereotype.Service;

/** 操作日志服务实现。 */
@Service
public class OperationLogServiceImpl extends ServiceImpl<OperationLogMapper, OperationLog> implements OperationLogService {
}
