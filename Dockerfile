# ==============================================================================
# Stage 1: Build & Test (Maven + Eclipse Temurin JDK 21)
# ==============================================================================
FROM maven:3.9-eclipse-temurin-21-alpine AS builder

WORKDIR /build

# Cache Maven dependencies before copying application sources
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy sources, run unit tests, and package WAR
COPY src ./src
RUN mvn clean package -B

# ==============================================================================
# Stage 2: Production Runtime (Apache Tomcat 10.1 + JDK 21)
# ==============================================================================
FROM tomcat:10.1-jdk21-temurin

# Remove default Tomcat apps, bind dynamic Railway PORT, and trust reverse proxy headers
RUN rm -rf /usr/local/tomcat/webapps/* /usr/local/tomcat/webapps.dist \
    && sed -i 's/port="8005"/port="-1"/' /usr/local/tomcat/conf/server.xml \
    && sed -i 's/port="8080"/port="${port.http}"/' /usr/local/tomcat/conf/server.xml \
    && sed -i 's|</Host>|  <Valve className="org.apache.catalina.valves.RemoteIpValve" remoteIpHeader="x-forwarded-for" protocolHeader="x-forwarded-proto" internalProxies=".*" />\n      </Host>|' /usr/local/tomcat/conf/server.xml \
    && grep -q 'port="${port.http}"' /usr/local/tomcat/conf/server.xml \
    && grep -q 'RemoteIpValve' /usr/local/tomcat/conf/server.xml

# Deploy WAR as ROOT.war so the portal serves at /
COPY --from=builder /build/target/*.war /usr/local/tomcat/webapps/ROOT.war

# Run Tomcat as a dedicated non-root user
RUN groupadd --system tomcat \
    && useradd --system --gid tomcat --no-create-home tomcat \
    && chown -R tomcat:tomcat /usr/local/tomcat

USER tomcat

ENV PORT=8080 \
    LANG=C.UTF-8 \
    LC_ALL=C.UTF-8 \
    TZ=America/Lima \
    CATALINA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -Djava.security.egd=file:/dev/./urandom -Dfile.encoding=UTF-8 -Duser.timezone=America/Lima"

EXPOSE 8080

CMD ["sh", "-c", "export CATALINA_OPTS=\"$CATALINA_OPTS -Dport.http=${PORT:-8080}\"; exec catalina.sh run"]
