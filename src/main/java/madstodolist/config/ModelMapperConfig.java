package madstodolist.config;

import madstodolist.dto.CategoriaData;
import madstodolist.dto.ResponsableData;
import madstodolist.dto.TareaData;
import madstodolist.model.Categoria;
import madstodolist.model.Tarea;
import org.modelmapper.ModelMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Comparator;
import java.util.stream.Collectors;

@Configuration
public class ModelMapperConfig {

    @Bean
    public ModelMapper modelMapper() {
        ModelMapper modelMapper = new ModelMapper();
        // Las categorías de una tarea (un conjunto) se pasan a mano: sus ids y sus datos,
        // ordenadas por nombre para que se muestren siempre igual
        modelMapper.typeMap(Tarea.class, TareaData.class)
                .addMappings(m -> {
                    m.skip(TareaData::setCategoriaIds);
                    m.skip(TareaData::setCategorias);
                    m.skip(TareaData::setResponsableIds);
                    m.skip(TareaData::setResponsables);
                })
                .setPostConverter(contexto -> {
                    Tarea tarea = contexto.getSource();
                    TareaData data = contexto.getDestination();
                    data.setCategorias(tarea.getCategorias().stream()
                            .sorted(Comparator.comparing(Categoria::getNombre, String.CASE_INSENSITIVE_ORDER))
                            .map(c -> modelMapper.map(c, CategoriaData.class))
                            .collect(Collectors.toList()));
                    data.setCategoriaIds(data.getCategorias().stream()
                            .map(CategoriaData::getId).collect(Collectors.toList()));
                    data.setResponsables(tarea.getResponsables().stream()
                            .map(u -> new ResponsableData(u.getId(), u.getNombre(), u.getEmail(), u.getGithubLogin()))
                            .sorted(Comparator.comparing(ResponsableData::getNombre, String.CASE_INSENSITIVE_ORDER))
                            .collect(Collectors.toList()));
                    data.setResponsableIds(data.getResponsables().stream()
                            .map(ResponsableData::getId).collect(Collectors.toList()));
                    return data;
                });
        return modelMapper;
    }
}
