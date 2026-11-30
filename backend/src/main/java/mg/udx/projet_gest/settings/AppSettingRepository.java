package mg.udx.projet_gest.settings;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AppSettingRepository extends JpaRepository<AppSettingEntity, String> {

    List<AppSettingEntity> findAllByOrderByCategoryAscPositionAsc();
}
