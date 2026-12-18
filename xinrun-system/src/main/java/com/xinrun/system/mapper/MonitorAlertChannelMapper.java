package com.xinrun.system.mapper;

import com.xinrun.system.domain.MonitorAlertChannel;

import java.util.List;

/**
 * Alert channel mapper.
 */
public interface MonitorAlertChannelMapper {
    MonitorAlertChannel selectMonitorAlertChannelById(Long id);

    List<MonitorAlertChannel> selectTelegramChannelList(MonitorAlertChannel channel);

    List<MonitorAlertChannel> selectAlertChannelsByCreateBy(String createBy);

    List<MonitorAlertChannel> selectEnabledTelegramChannelsByCreateBy(String createBy);

    Long countAlertChannelByCreateBy(String createBy);

    List<MonitorAlertChannel> selectAssignedChannelsByAppId(Long appId);

    List<MonitorAlertChannel> selectAssignedChannelsByAppIds(List<Long> appIds);

    List<MonitorAlertChannel> selectEnabledChannelsByAppId(Long appId);

    MonitorAlertChannel selectTelegramChannelByChatId(String chatId);

    int insertMonitorAlertChannel(MonitorAlertChannel channel);

    int updateMonitorAlertChannel(MonitorAlertChannel channel);

    int deleteMonitorAlertChannelById(Long id);
}
