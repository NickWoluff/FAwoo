# 在此处集中维护 FAwoo 特有的 R8 规则。各依赖的消费者规则由 AGP 合并。

# 类型安全导航按序列化描述符中的完整类名查找此枚举，并按名称解析枚举值。
-keep enum com.nickwoluff.fawoo.data.model.ProfileTab { *; }
