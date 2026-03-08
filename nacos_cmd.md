docker run --name nacos-standalone-derby \
    -e MODE=standalone \
    -e NACOS_AUTH_TOKEN=NjNmNDk0NWQ5MjFkNTk5ZjI3YWU0ZmRmNWJhZGEzZjE= \
    -e NACOS_AUTH_IDENTITY_KEY=yongjiang \
    -e NACOS_AUTH_IDENTITY_VALUE=baidu@123 \
    -p 8080:8080 \
    -p 8848:8848 \
    -p 9848:9848 \
    -d nacos/nacos-server:latest