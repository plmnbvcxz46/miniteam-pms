package org.miniteam.pms.project.mapper;

import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.miniteam.pms.project.entity.Project;

@Mapper
public interface ProjectMapper {

    /** userId 用来带出这个人在项目里的角色（my_role） */
    Project findById(@Param("id") Long id, @Param("userId") Long userId);

    /** all 为真时返回全部项目（系统管理员），否则只返回 userId 加入的 */
    List<Project> list(@Param("userId") Long userId, @Param("all") boolean all, @Param("status") String status);

    /** 还没归档、开始日期不晚于 date 的项目（每日生成往期快照用） */
    List<Project> listForSnapshot(@Param("date") LocalDate date);

    void insert(Project project);

    void update(
            @Param("id") Long id,
            @Param("name") String name,
            @Param("description") String description,
            @Param("startDate") LocalDate startDate,
            @Param("planEnd") LocalDate planEnd);

    void archive(@Param("id") Long id, @Param("actualEnd") LocalDate actualEnd);

    /** 取消归档：状态改回进行中，清掉实际结束日期 */
    void restore(@Param("id") Long id);

    void delete(@Param("id") Long id);
}
