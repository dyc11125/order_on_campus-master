package com.dyc.ooc.domain.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PageResult {
    private List<TCanteen> records; //数据
    private Integer current;//当前页
    private Integer size; //每页条数
    private Integer pages;//总页数
    private Integer total; //全部食堂总条数
}
