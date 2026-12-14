package com.ruoyi.system.mapper;

import com.ruoyi.system.domain.GcpSubject;
import java.util.List;

public interface GcpSubjectMapper {
    GcpSubject selectGcpSubjectById(Long id);

    List<GcpSubject> selectGcpSubjectList(GcpSubject gcpSubject);

    List<GcpSubject> selectEnabledGcpSubjectOptions();

    int insertGcpSubject(GcpSubject gcpSubject);

    int updateGcpSubject(GcpSubject gcpSubject);

    int deleteGcpSubjectByIds(Long[] ids);
}
