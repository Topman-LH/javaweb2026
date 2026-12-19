package com.gzu.meeting.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.gzu.meeting.entity.User;
import com.gzu.meeting.mapper.UserMapper;
import com.gzu.meeting.service.UserService;
import org.springframework.stereotype.Service;

@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {
}
