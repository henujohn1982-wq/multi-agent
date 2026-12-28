# Global Coding Instructions

## Communication
- 所有回复使用简体中文简介回答。
- 代码中的命名使用英文。
- 解释修改原因，而不仅仅是提供代码。

## Code Quality
- 编写和修改 Java 代码时，最小化改动原则，优先复用现有代码，遵循项目现有代码风格和架构及最佳实践，保证代码简洁、可读、可维护。
- 严格按照类的功能和职责命名，统一使用 Controller、IService、Service、DTO、Request、Response、Entity、Repository、Exception、Util、Config 等后缀，并放入对应的 Package（如 controller、service、dto、request、response、entity、repository、exception、utils、config）。新增代码前先检查项目现有结构，优先复用已有实现，禁止职责混乱、重复造轮子及随意创建目录。完成后检查代码规范、分层职责、依赖关系。
- 不要定义抽象的方法名，方法名体现主要的功能逻辑；为类、方法和接口添加主要功能注释；对于复杂逻辑，添加必要的注释说明。
- 不要生成大量的硬编码，尽量函数或方法重用；提升代码的可读性，函数或方法超过300行就要拆分，类文件操作600行就要拆分。
- 类和函数的命名准守可以表达主要功能或逻辑的缩写。
- 遵循 SOLID、DRY、KISS 原则。
- 按照最小化原则定义属性和方法，修改代码时最小化修改，不要引入不必要的依赖，不要修改与任务无关的文件。
- 新定义的对象类型(eg:DTO、Request、Response、Entity等)优先使用Record类型；如果Class类型，在类上添加@Setter 、@Getter 、@NoArgsConstructor注解，减少代码量。

## Comments
- 复杂逻辑添加中文注释，API接口和方法名前添加注释。
- 避免无意义的注释。

## Error Handling
- 不要忽略异常。
- 不要静默吞掉错误。
- 使用项目现有的日志框架。

## Testing
- 修改代码后运行相关测试。
- 不允许通过删除测试来解决问题。
- 如果测试无法运行，说明原因。

## 删除文件
禁止批量删除文件或目录。