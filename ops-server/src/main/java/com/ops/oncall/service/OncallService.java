package com.ops.oncall.service;

import com.ops.adapter.notify.NotifyAdapter;
import com.ops.common.BizException;
import com.ops.oncall.model.OncallSchedule;
import com.ops.oncall.repo.OncallScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OncallService {
    private final OncallScheduleRepository repo;
    private final NotifyAdapter notifyAdapter;

    @Value("${ops.portal.base-url:http://localhost:5173}")
    private String portalBaseUrl;

    public List<OncallSchedule> list() {
        return repo.findAll();
    }

    public OncallSchedule getByGroup(String group) {
        return repo.findByGroupName(group).orElseThrow(() -> new BizException(404, "值班组不存在"));
    }

    @Transactional
    public OncallSchedule upsert(OncallSchedule schedule) {
        OncallSchedule existing = repo.findByGroupName(schedule.getGroupName()).orElse(null);
        if (existing == null) {
            return repo.save(schedule);
        }
        existing.setMembers(schedule.getMembers());
        existing.setPrimaryUser(schedule.getPrimaryUser());
        existing.setBackupUser(schedule.getBackupUser());
        existing.setChannel(schedule.getChannel());
        return repo.save(existing);
    }

    public void notifyGroup(String groupName, String title, String path) {
        OncallSchedule schedule = repo.findByGroupName(groupName).orElse(null);
        String deepLink = portalBaseUrl + (path.startsWith("/") ? path : "/" + path);
        String to = schedule == null ? "platform" : schedule.getPrimaryUser();
        String channel = schedule == null ? "im" : schedule.getChannel();
        notifyAdapter.send(channel, title, "to=" + to + " link=" + deepLink);
    }

    public List<String> members(String groupName) {
        return repo.findByGroupName(groupName)
                .map(s -> Arrays.stream(s.getMembers().split(",")).map(String::trim).filter(x -> !x.isEmpty()).toList())
                .orElse(List.of());
    }
}
